package dev.albedo.core;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.ServerRule;

import java.util.Objects;

/** Per-visit server override state: host and any temporary state chosen on a ruled server. */
final class ServerVisit {
    private String host;
    private Config.State chosen;

    String host() {
        return host;
    }

    boolean join(String next) {
        if (Objects.equals(next, host)) return false;
        host = next;
        chosen = null;
        return true;
    }

    Config choose(Config next, Config.State state) {
        if (host != null && next.serverRule(host) != null) {
            chosen = state;
            return next;
        }
        return next.withState(state);
    }

    Config effective(Config stored) {
        ServerRule rule = host == null ? null : stored.serverRule(host);
        // The chosen state belongs to the rule, so a removed rule clears it too.
        if (rule == null) chosen = null;
        if (chosen != null && stored.profiles().containsKey(chosen.profile)) return stored.withState(chosen);
        return byRule(stored);
    }

    /** What the settings give here while the player has chosen nothing else. */
    Config byRule(Config stored) {
        ServerRule rule = host == null ? null : stored.serverRule(host);
        if (rule == null) return stored;
        return rule.profile() == null ? stored.withEnabled(false) : stored.withState(new Config.State(true, rule.profile()));
    }
}
