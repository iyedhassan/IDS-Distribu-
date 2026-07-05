package worker;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Worker Node — a TCP server that listens for events from the Analysis Server,
 * applies detection rules, and returns alerts.
 *
 * <p>Each Worker runs on a dedicated TCP port. Multiple Workers can run
 * simultaneously on different ports to scale detection capacity.
 *
 * <p>Usage:
 * <pre>
 *   java worker.WorkerNode 5000   # Start Worker on port 5000
 *   java worker.WorkerNode 5001   # Start Worker on port 5001
 * </pre>
 *
 * @author IDS Project
 * @version 1.0
 */
public class WorkerNode {

    /** Default TCP port if none is provided as argument */
    private static final int DEFAULT_PORT = 5000;

    /** Thread pool for handling concurrent connections from the server */
    private final ExecutorService threadPool;

    /** The detection engine shared across all connection handlers */
    private final DetectionEngine engine;

    /** TCP port this worker listens on */
    private final int port;

    /** Human-readable identifier for this worker */
    private final String workerId;

    /**
     * Constructs a WorkerNode on the given port.
     *
     * @param port TCP port to listen on
     */
    public WorkerNode(int port) {
        this.port = port;
        this.workerId = "Worker-" + port;
        this.engine = new DetectionEngine();
        this.threadPool = Executors.newCachedThreadPool();
    }

    /**
     * Starts the TCP server, accepting connections indefinitely.
     * Each incoming connection is handled in a separate thread.
     */
    public void start() {
        log("Starting on port " + port + "...");
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log("Ready — waiting for connections...");
            log("============================================");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                log("New connection from " + clientSocket.getInetAddress().getHostAddress());
                // Handle each connection in the thread pool
                threadPool.execute(new WorkerHandler(clientSocket, engine, workerId));
            }
        } catch (IOException e) {
            log("Server error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Logs a message to console with this worker's identifier.
     *
     * @param message the message to log
     */
    private void log(String message) {
        System.out.println("[" + workerId + "] " + message);
    }

    /**
     * Entry point. Reads the port number from args or uses default 5000.
     *
     * @param args optional: args[0] = TCP port number
     */
    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("[WorkerNode] Invalid port argument, using default " + DEFAULT_PORT);
            }
        }
        new WorkerNode(port).start();
    }
}
