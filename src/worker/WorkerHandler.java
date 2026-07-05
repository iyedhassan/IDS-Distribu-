package worker;

import model.Alert;
import model.Event;

import java.io.*;
import java.net.Socket;

/**
 * Handles a single TCP connection from the Analysis Server.
 * Runs in its own thread, deserializes the incoming Event,
 * applies detection rules via the shared DetectionEngine,
 * and serializes the resulting Alert back.
 *
 * @author IDS Project
 * @version 1.0
 */
public class WorkerHandler implements Runnable {

    /** The TCP socket connection from the server */
    private final Socket socket;

    /** Shared detection engine (thread-safe) */
    private final DetectionEngine engine;

    /** Worker identifier for logging */
    private final String workerId;

    /**
     * Constructs a handler for one incoming connection.
     *
     * @param socket   the accepted TCP socket
     * @param engine   the shared detection engine
     * @param workerId human-readable worker identifier (e.g. "Worker-1")
     */
    public WorkerHandler(Socket socket, DetectionEngine engine, String workerId) {
        this.socket = socket;
        this.engine = engine;
        this.workerId = workerId;
    }

    /**
     * Reads an Event from the socket, analyzes it, and writes back the Alert.
     * Closes the socket when done.
     */
    @Override
    public void run() {
        try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {

            // Deserialize incoming event
            Event event = (Event) in.readObject();
            log("Received event: " + event);

            // Apply detection rules
            Alert alert = engine.analyze(event);
            log("Generated alert: " + alert);

            // Send alert back to server
            out.writeObject(alert);
            out.flush();

        } catch (IOException | ClassNotFoundException e) {
            log("Error handling connection: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    /**
     * Logs a message to the console with worker prefix.
     *
     * @param message the message to log
     */
    private void log(String message) {
        System.out.println("[" + workerId + "] " + message);
    }
}
