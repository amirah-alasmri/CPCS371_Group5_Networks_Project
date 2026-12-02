/*Group 5:
Section AAR
Lara Alfaiz 2406074
Bateel Bandar 2405950
Haneen Almalki 2406175
Amirah Alasmri 2405903
*/



import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class QueueServer {
    private static final int DEFAULT_PORT = 5000;

    private int counterNumber = 1; // Used to generate sequential counter IDs (C1, C2, ...)
    // Stores currently connected counters by their ID
    private final Map<String, CounterData> activeCounters = new ConcurrentHashMap<>();
    // Keeps an ordered history of all accepted updates during the session
    private final List<QueueUpdate> updateHistory = Collections.synchronizedList(new ArrayList<>());
    // List of active client handlers for broadcasting alerts
    private final List<HandleClient> connectedClients = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        int port = DEFAULT_PORT;

        // Check if a custom port number was passed in command-line arguments
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Invalid port number. Using default port " + DEFAULT_PORT);
            }
        }

        QueueServer server = new QueueServer();
        server.startServer(port);
    }

    
    // Opens the server socket and continuously accepts incoming client connections.
     
    public void startServer(int port) {
        ServerLogger.log("Server started on port " + port);
        System.out.println("QueueServer is running on port " + port + "...");

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                // Wait for a new client to connect
                Socket clientSocket = serverSocket.accept();

                // Assign a unique counter ID and create its initial PENDING state
                String counterId = generateCounterId();
                CounterData counter = new CounterData(counterId);
                activeCounters.put(counterId, counter);

                String clientAddress = clientSocket.getInetAddress().getHostAddress();
                ServerLogger.log(counterId + " connected from " + clientAddress);

                // Create a handler and run it in a separate thread for this client
                HandleClient clientHandler = new HandleClient(clientSocket, counter, this);
                connectedClients.add(clientHandler);

                Thread clientThread = new Thread(clientHandler);
                clientThread.start();
            }
        } catch (IOException e) {
            ServerLogger.log("Server stopped due to error: " + e.getMessage());
            System.err.println("Server error: " + e.getMessage());
        }
    }

    // Synchronized so two clients never get the same counter ID
    private synchronized String generateCounterId() {
        String id = "C" + counterNumber;
        counterNumber++;
        return id;
    }

    // Sends a congestion alert message to all currently connected clients.
     
    public void broadcastAlert(String alertMessage) {
        ServerLogger.log("Broadcast " + alertMessage);
        // Synchronize on the list while iterating to avoid concurrent modification
        synchronized (connectedClients) {
            for (HandleClient client : connectedClients) {
                client.sendMessage(alertMessage);
            }
        }
    }

    // Removes a disconnected client from active maps/lists while keeping its history
    public void removeClient(String counterId, HandleClient clientHandler) {
        activeCounters.remove(counterId);
        connectedClients.remove(clientHandler);
        ServerLogger.log(counterId + " disconnected");
    }

    // Appends a new valid queue update to the session history
    public void addHistoryRecord(QueueUpdate update) {
        updateHistory.add(update);
    }

    // Returns the current queue length (or PENDING) for all connected counters sorted by ID.
     
    public String getStatus() {
        if (activeCounters.isEmpty()) {
            return "OK STATUS NONE";
        }

        // Sort counters numerically by the number after 'C' (so C2 comes before C10)
        List<CounterData> counters = new ArrayList<>(activeCounters.values());
        counters.sort((c1, c2) -> {
            int id1 = Integer.parseInt(c1.getCounterId().substring(1));
            int id2 = Integer.parseInt(c2.getCounterId().substring(1));
            return Integer.compare(id1, id2);
        });

        StringBuilder response = new StringBuilder("OK STATUS ");
        for (int i = 0; i < counters.size(); i++) {
            CounterData c = counters.get(i);
            String state = c.isPending() ? "PENDING" : String.valueOf(c.getQueueLength());
            response.append(c.getCounterId()).append("=").append(state);

            if (i < counters.size() - 1) {
                response.append("; ");
            }
        }
        return response.toString();
    }

    // Calculates the sum of queue lengths across all active non-pending counters.

    public String getTotal() {
        int sum = 0;
        for (CounterData c : activeCounters.values()) {
            // Skip counters that have not sent an update yet
            if (!c.isPending()) {
                sum += c.getQueueLength();
            }
        }
        return "OK TOTAL " + sum;
    }

    // Finds the active counter with the smallest queue length (breaks ties using smaller numeric ID).

    public String getShortest() {
        CounterData shortestCounter = null;

        for (CounterData c : activeCounters.values()) {
            if (c.isPending()) {
                continue;
            }

            if (shortestCounter == null) {
                shortestCounter = c;
            } else {
                int currentQueue = c.getQueueLength();
                int shortestQueue = shortestCounter.getQueueLength();

                if (currentQueue < shortestQueue) {
                    shortestCounter = c;
                } else if (currentQueue == shortestQueue) {
                    // Tie-breaking rule: pick the counter with the smaller numeric ID
                    int currentIdNum = Integer.parseInt(c.getCounterId().substring(1));
                    int shortestIdNum = Integer.parseInt(shortestCounter.getCounterId().substring(1));
                    if (currentIdNum < shortestIdNum) {
                        shortestCounter = c;
                    }
                }
            }
        }

        if (shortestCounter == null) {
            return "OK SHORTEST NONE";
        }
        return "OK SHORTEST " + shortestCounter.getCounterId() + " " + shortestCounter.getQueueLength();
    }

    // Returns the last n accepted updates in chronological order.
    public String getRecent(int n) {
        synchronized (updateHistory) {
            if (updateHistory.isEmpty()) {
                return "OK RECENT NONE";
            }

            // If n is larger than total records, return all available records from index 0
            int totalRecords = updateHistory.size();
            int startIndex = Math.max(0, totalRecords - n);

            StringBuilder response = new StringBuilder("OK RECENT ");
            for (int i = startIndex; i < totalRecords; i++) {
                response.append(updateHistory.get(i).toRecentFormat());
                if (i < totalRecords - 1) {
                    response.append("; ");
                }
            }
            return response.toString();
        }
    }
}
