package client;

import model.Alert;
import model.Event;
import server.IDSService;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Sensor Client — simulates a network machine sending events to the IDS server.
 *
 * <p>Each Sensor connects to the RMI server, generates a series of
 * network events (IP, port, action), submits them in batch, and displays
 * the resulting alerts.
 *
 * <p>Usage:
 * <pre>
 *   java client.SensorClient              # Uses default scenario
 *   java client.SensorClient scan         # Triggers SCAN scenario
 *   java client.SensorClient bruteforce   # Triggers BRUTE_FORCE scenario
 *   java client.SensorClient mixed        # Mixed scenario (default)
 * </pre>
 *
 * @author IDS Project
 * @version 1.0
 */
public class SensorClient {

    /** RMI server host */
    private static final String SERVER_HOST = "localhost";

    /** RMI registry port */
    private static final int RMI_PORT = 1099;

    /** RMI service name */
    private static final String SERVICE_NAME = "IDSService";

    /**
     * Entry point. Connects to the RMI server and sends events based on
     * the optional command-line argument.
     *
     * @param args optional scenario selector: scan | bruteforce | mixed
     */
    public static void main(String[] args) {
        String scenario = (args.length > 0) ? args[0].toLowerCase() : "mixed";

        try {
            // Locate the RMI registry and look up the service
            log("Connecting to RMI server at " + SERVER_HOST + ":" + RMI_PORT + "...");
            Registry registry = LocateRegistry.getRegistry(SERVER_HOST, RMI_PORT);
            IDSService service = (IDSService) registry.lookup(SERVICE_NAME);
            log("Connected to IDSService.");
            log("============================================");

            // Build events based on selected scenario
            Event[] events = buildScenario(scenario);

            // Submit all events to the server
            log("Submitting " + events.length + " event(s) — Scenario: " + scenario.toUpperCase());
            log("--------------------------------------------");
            for (Event e : events) {
                log("Sending: " + e);
            }
            log("--------------------------------------------");

            // Receive and display alerts
            Alert[] alerts = service.submitEvents(events);
            log("============================================");
            log("RESULTS:");
            log("============================================");
            for (Alert a : alerts) {
                log(a.toString());
            }

        } catch (Exception e) {
            System.err.println("[CLIENT] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Builds an array of events matching the requested scenario.
     *
     * <ul>
     *   <li><b>scan</b> — one IP probing multiple ports (triggers SCAN)</li>
     *   <li><b>bruteforce</b> — one IP with repeated FAIL actions (triggers BRUTE_FORCE)</li>
     *   <li><b>mixed</b> — combination of scan, brute force, and normal traffic</li>
     * </ul>
     *
     * @param scenario the scenario name
     * @return array of Events for the scenario
     */
    private static Event[] buildScenario(String scenario) {
        switch (scenario) {
            case "scan":
                // Port scanning: same IP hits 5 different ports
                return new Event[]{
                        new Event("192.168.1.5", 22, "CONNECT"),
                        new Event("192.168.1.5", 23, "CONNECT"),
                        new Event("192.168.1.5", 80, "CONNECT"),
                        new Event("192.168.1.5", 443, "CONNECT"),
                        new Event("192.168.1.5", 8080, "CONNECT")
                };

            case "bruteforce":
                // Brute force: same IP repeatedly FAIL on same port
                return new Event[]{
                        new Event("10.0.0.1", 22, "FAIL"),
                        new Event("10.0.0.1", 22, "FAIL"),
                        new Event("10.0.0.1", 22, "FAIL"),
                        new Event("10.0.0.1", 22, "FAIL"),
                        new Event("10.0.0.1", 22, "FAIL"),
                        new Event("10.0.0.1", 22, "FAIL")
                };

            case "mixed":
            default:
                // Mixed: scan + brute force + normal — matches the spec's example
                return new Event[]{
                        // Scan sequence (192.168.1.5)
                        new Event("192.168.1.5", 22, "CONNECT"),
                        new Event("192.168.1.5", 23, "CONNECT"),
                        new Event("192.168.1.5", 80, "CONNECT"),
                        // Brute force sequence (10.0.0.1)
                        new Event("10.0.0.1", 21, "FAIL"),
                        new Event("10.0.0.1", 21, "FAIL"),
                        new Event("10.0.0.1", 21, "FAIL"),
                        new Event("10.0.0.1", 21, "FAIL"),
                        new Event("10.0.0.1", 21, "FAIL"),
                        // Normal traffic (172.16.0.100)
                        new Event("172.16.0.100", 80, "CONNECT"),
                        new Event("172.16.0.100", 443, "CONNECT")
                };
        }
    }

    /**
     * Logs a message to console with client prefix.
     *
     * @param message the message to log
     */
    private static void log(String message) {
        System.out.println("[CLIENT] " + message);
    }
}
