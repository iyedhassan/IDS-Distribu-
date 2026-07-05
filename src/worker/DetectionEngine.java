package worker;

import model.Alert;
import model.Event;

import java.util.*;

/**
 * Detection engine that applies IDS rules to classify network events.
 *
 * <p>Rules evaluated in priority order:
 * <ol>
 *   <li><b>SCAN</b> — same source IP contacts 3+ distinct ports</li>
 *   <li><b>BRUTE_FORCE</b> — same source IP generates 5+ FAIL actions</li>
 *   <li><b>NORMAL</b> — no anomaly detected</li>
 * </ol>
 *
 * <p>The engine maintains per-session state (IP → ports seen, IP → fail count)
 * across all events received during the Worker's lifetime.
 *
 * @author IDS Project
 * @version 1.0
 */
public class DetectionEngine {

    /** Minimum distinct ports to trigger SCAN alert */
    private static final int SCAN_PORT_THRESHOLD = 3;

    /** Minimum FAIL occurrences to trigger BRUTE_FORCE alert */
    private static final int BRUTE_FORCE_THRESHOLD = 5;

    /** Tracks distinct ports seen per source IP (for SCAN detection) */
    private final Map<String, Set<Integer>> portHistory = new HashMap<>();

    /** Tracks consecutive FAIL count per source IP (for BRUTE_FORCE detection) */
    private final Map<String, Integer> failHistory = new HashMap<>();

    /**
     * Analyzes an event and returns the appropriate Alert.
     * Updates internal state before evaluating rules.
     *
     * @param event the network event to analyze
     * @return an Alert of type SCAN, BRUTE_FORCE, or NORMAL
     */
    public synchronized Alert analyze(Event event) {
        String ip = event.getIpSource();
        int port = event.getPort();
        String action = event.getAction();

        // Update port tracking
        portHistory.computeIfAbsent(ip, k -> new HashSet<>()).add(port);

        // Update FAIL tracking
        if ("FAIL".equalsIgnoreCase(action)) {
            failHistory.merge(ip, 1, Integer::sum);
        } else {
            // Reset fail counter on non-FAIL actions
            failHistory.remove(ip);
        }

        // --- Rule 1 (highest priority): SCAN detection ---
        Set<Integer> ports = portHistory.get(ip);
        if (ports != null && ports.size() >= SCAN_PORT_THRESHOLD) {
            String msg = String.format(
                    "Scan de ports détecté pour %s — Ports ciblés : %s",
                    ip, ports.toString()
            );
            return new Alert("SCAN", msg);
        }

        // --- Rule 2: BRUTE_FORCE detection ---
        int failCount = failHistory.getOrDefault(ip, 0);
        if (failCount >= BRUTE_FORCE_THRESHOLD) {
            String msg = String.format(
                    "Tentatives de brute force détectées pour %s — %d tentatives FAIL consécutives",
                    ip, failCount
            );
            return new Alert("BRUTE_FORCE", msg);
        }

        // --- Rule 3 (lowest priority): NORMAL ---
        String msg = String.format(
                "Activité normale pour %s — PORT=%d ACTION=%s",
                ip, port, action
        );
        return new Alert("NORMAL", msg);
    }

    /**
     * Resets all internal detection state.
     * Useful for starting a fresh analysis session.
     */
    public synchronized void reset() {
        portHistory.clear();
        failHistory.clear();
    }
}
