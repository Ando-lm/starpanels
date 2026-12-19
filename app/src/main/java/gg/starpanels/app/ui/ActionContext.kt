package gg.starpanels.app.ui

import gg.starpanels.app.data.UiState

/** Convenience checks shared by all screens: is an allowlisted action usable right now? */
class ActionContext(val state: UiState) {
    val offline: Boolean get() = state.offline

    fun available(action: String): Boolean =
        !state.offline && !state.readOnly && state.catalog.actions.any { it.name == action }

    fun pending(action: String): Boolean = state.pendingActions.containsKey(action)

    fun enabled(action: String): Boolean = available(action) && !pending(action)

    fun eitherPending(vararg actions: String): Boolean = actions.any { pending(it) }

    fun eitherEnabled(vararg actions: String): Boolean = actions.any { enabled(it) }

    /**
     * Master ship-power command. Prefer the absolute setter matching the current telemetry state
     * (idempotent, no blind toggling); fall back to the allowlisted toggle if setters are missing.
     */
    fun powerAction(powered: Boolean): String {
        val preferred = if (powered) "v_power_set_off" else "v_power_set_on"
        return if (available(preferred)) preferred else "v_power_toggle"
    }
}
