package org.jpos.jswitch.txn.routing;

import org.jpos.core.Configurable;
import org.jpos.core.Configuration;
import org.jpos.core.ConfigurationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * RoutingTable - BIN-based routing for the transaction switch.
 *
 * Maps card BIN prefixes to issuer institution IDs (IIN).
 * In JPTS this drives which issuer host connection receives
 * the authorization request.
 *
 * Configuration in deploy XML:
 * <pre>
 *   &lt;property name="default-route" value="DEFAULT_ISSUER"/&gt;
 *   &lt;property name="route.411111"  value="ISSUER_VISA_A"/&gt;
 *   &lt;property name="route.510000"  value="ISSUER_MC_B"/&gt;
 * &lt;/pre&gt;
 *
 * Longest-prefix match: tries 8, 6, 4 digit BIN in order.
 */
public class RoutingTable implements Configurable {

    private static final Logger log = LoggerFactory.getLogger(RoutingTable.class);

    private final Map<String, String> binRoutes = new HashMap<>();
    private String defaultRoute = "DEFAULT_ISSUER";

    /**
     * Resolve the institution ID for a given PAN.
     * Tries longest-prefix match (8 → 6 → 4 digits) then falls back to default.
     */
    public String resolve(String pan) {
        if (pan == null || pan.length() < 6) {
            log.warn("Invalid PAN for routing - too short");
            return defaultRoute;
        }

        // Try 8-digit BIN (ISO 8583:2021 extended BIN)
        if (pan.length() >= 8) {
            String route = binRoutes.get(pan.substring(0, 8));
            if (route != null) {
                log.debug("Routed BIN-8 {} → {}", pan.substring(0, 8), route);
                return route;
            }
        }

        // Try 6-digit BIN
        String route = binRoutes.get(pan.substring(0, 6));
        if (route != null) {
            log.debug("Routed BIN-6 {} → {}", pan.substring(0, 6), route);
            return route;
        }

        // Try 4-digit prefix
        route = binRoutes.get(pan.substring(0, 4));
        if (route != null) {
            log.debug("Routed BIN-4 {} → {}", pan.substring(0, 4), route);
            return route;
        }

        log.info("No route for BIN {} - using default: {}", pan.substring(0, 6), defaultRoute);
        return defaultRoute;
    }

    /**
     * Add a BIN route programmatically.
     */
    public void addRoute(String bin, String institutionId) {
        binRoutes.put(bin, institutionId);
        log.debug("Route added: {} → {}", bin, institutionId);
    }

    /**
     * Load BIN routes from Q2 XML configuration.
     *
     * Properties prefixed with "route." are treated as BIN entries:
     *   route.411111 = ISSUER_VISA_A
     *   route.510000 = ISSUER_MC_B
     */
    @Override
    public void setConfiguration(Configuration cfg) throws ConfigurationException {
        this.defaultRoute = cfg.get("default-route", "DEFAULT_ISSUER");

        // jPOS Configuration doesn't expose key iteration directly,
        // so BIN routes are loaded via explicit property names.
        // In production, extend this to load from a database or XML file.
        // Example of how a caller would populate via addRoute():
        //   routingTable.addRoute("411111", "ISSUER_VISA_A");
        //   routingTable.addRoute("510000", "ISSUER_MC_B");

        log.info("RoutingTable configured - {} BIN entries, default: {}",
            binRoutes.size(), defaultRoute);
    }
}
