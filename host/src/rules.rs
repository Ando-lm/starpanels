//! Default alert pack and validation of rule edits coming from the tablet.

use crate::model::{NotifyConfig, RuleConfig};

pub const CONTEXTS: [&str; 4] = ["inFlight", "landed", "onFoot", "combat"];

fn notify(sound: bool, vibration: bool, tts: bool, repeat_audio: bool) -> NotifyConfig {
    NotifyConfig {
        sound,
        vibration,
        tts,
        repeat_audio,
    }
}

#[allow(clippy::too_many_arguments)]
fn threshold(
    id: &str,
    title: &str,
    description: &str,
    family: &str,
    warning: f32,
    critical: f32,
    hysteresis: f32,
    contexts: &[&str],
    enter_delay_ms: u64,
    reminder_secs: u64,
    notify_cfg: NotifyConfig,
) -> RuleConfig {
    RuleConfig {
        id: id.to_owned(),
        title: title.to_owned(),
        description: description.to_owned(),
        family: family.to_owned(),
        kind: "threshold".to_owned(),
        enabled: true,
        severity: "critical".to_owned(),
        warning_threshold: Some(warning),
        critical_threshold: Some(critical),
        hysteresis: Some(hysteresis),
        value_unit: Some("percent".to_owned()),
        enter_delay_ms,
        reminder_secs,
        contexts: contexts.iter().map(|s| (*s).to_owned()).collect(),
        notify: notify_cfg,
    }
}

#[allow(clippy::too_many_arguments)]
fn special(
    id: &str,
    title: &str,
    description: &str,
    family: &str,
    severity: &str,
    contexts: &[&str],
    enter_delay_ms: u64,
    reminder_secs: u64,
    notify_cfg: NotifyConfig,
) -> RuleConfig {
    RuleConfig {
        id: id.to_owned(),
        title: title.to_owned(),
        description: description.to_owned(),
        family: family.to_owned(),
        kind: "special".to_owned(),
        enabled: true,
        severity: severity.to_owned(),
        warning_threshold: None,
        critical_threshold: None,
        hysteresis: None,
        value_unit: None,
        enter_delay_ms,
        reminder_secs,
        contexts: contexts.iter().map(|s| (*s).to_owned()).collect(),
        notify: notify_cfg,
    }
}

/// Builds the default alert pack. All thresholds are initial proposals to tune in game.
pub fn default_rules() -> Vec<RuleConfig> {
    vec![
        threshold(
            "fuel.h2.low",
            "Hydrogen fuel",
            "Warns when hydrogen fuel drops below the threshold.",
            "fuel",
            0.25,
            0.10,
            0.05,
            &["inFlight", "landed"],
            1000,
            120,
            notify(true, true, false, true),
        ),
        threshold(
            "fuel.qt.low",
            "Quantum fuel",
            "Warns when quantum fuel drops below the threshold.",
            "fuel",
            0.20,
            0.05,
            0.05,
            &["inFlight", "landed"],
            1000,
            180,
            notify(true, true, false, true),
        ),
        special(
            "shield.disabled",
            "Shields disabled",
            "Shields installed but generators or emitters are off in flight.",
            "shields",
            "critical",
            &["inFlight"],
            1000,
            30,
            notify(true, true, false, true),
        ),
        threshold(
            "shield.low",
            "Shields below threshold",
            "Overall shield level is low or critical while shields are powered.",
            "shields",
            0.20,
            0.05,
            0.05,
            &["inFlight"],
            500,
            60,
            notify(true, true, false, true),
        ),
        threshold(
            "hull.low",
            "Hull below threshold",
            "Hull integrity is low or critical.",
            "hull",
            0.35,
            0.15,
            0.05,
            &["inFlight"],
            1000,
            120,
            notify(true, true, false, true),
        ),
        special(
            "threat.missile",
            "Incoming missile",
            "MISL annunciator in alarm state.",
            "threat",
            "critical",
            &["inFlight", "landed"],
            0,
            0,
            notify(true, true, false, false),
        ),
        special(
            "threat.hit",
            "Under fire",
            "HIT annunciator active: the ship has been hit.",
            "threat",
            "warning",
            &["inFlight", "landed"],
            0,
            0,
            notify(true, true, false, false),
        ),
        special(
            "threat.proximity",
            "Proximity",
            "PROX annunciator active: obstacle or collision danger nearby.",
            "threat",
            "warning",
            &["inFlight", "landed"],
            0,
            0,
            notify(true, true, false, false),
        ),
        special(
            "boost.critical",
            "Boost depleted",
            "Critical boost reserve: the afterburner disengages until it recovers.",
            "systems",
            "warning",
            &["inFlight"],
            0,
            0,
            notify(true, true, false, false),
        ),
        special(
            "systems.off",
            "Propulsion offline",
            "Reactors off, engines off or IFCS core inactive in flight.",
            "systems",
            "critical",
            &["inFlight"],
            1000,
            60,
            notify(true, true, false, true),
        ),
        threshold(
            "pilot.oxygen.low",
            "Low oxygen",
            "Pilot oxygen below the threshold while on foot or in EVA.",
            "pilot",
            0.25,
            0.10,
            0.05,
            &["onFoot"],
            1000,
            60,
            notify(true, true, false, true),
        ),
        threshold(
            "pilot.health.low",
            "Low health",
            "Pilot health below the threshold while on foot or in EVA.",
            "pilot",
            0.30,
            0.15,
            0.05,
            &["onFoot"],
            1000,
            120,
            notify(true, true, false, true),
        ),
        special(
            "combat.weapons_not_ready",
            "Weapons not ready",
            "No weapon ready to fire in Combat mode.",
            "combat",
            "warning",
            &["combat"],
            1000,
            60,
            notify(false, true, false, false),
        ),
        special(
            "combat.countermeasures_empty",
            "Countermeasures depleted",
            "Decoys or noise depleted in Combat mode.",
            "combat",
            "warning",
            &["combat"],
            1000,
            60,
            notify(false, true, false, false),
        ),
    ]
}

/// Italian titles and descriptions for the built-in rules, keyed by stable rule id.
fn italian_rule_text(id: &str) -> Option<(&'static str, &'static str)> {
    Some(match id {
        "fuel.h2.low" => ("Carburante H2", "Attenzione quando il carburante a idrogeno scende sotto la soglia."),
        "fuel.qt.low" => ("Carburante QT", "Attenzione quando il carburante quantico scende sotto la soglia."),
        "shield.disabled" => ("Scudi disabilitati", "Scudi presenti ma generatori o emettitori spenti in volo."),
        "shield.low" => ("Scudi sotto soglia", "Livello complessivo degli scudi basso o critico, con scudi alimentati."),
        "hull.low" => ("Scafo sotto soglia", "Integrità dello scafo bassa o critica."),
        "threat.missile" => ("Missile in arrivo", "Annunciatore MISL in stato di allarme."),
        "threat.hit" => ("Impatto subito", "Annunciatore HIT attivo: la nave è stata colpita."),
        "threat.proximity" => ("Prossimità", "Annunciatore PROX attivo: ostacolo o pericolo di collisione vicino."),
        "boost.critical" => ("Boost esaurito", "Riserva di boost critica: il postbruciatore si disattiva fino al recupero."),
        "systems.off" => ("Propulsione offline", "Reattori spenti, motori spenti o nucleo IFCS non attivo in volo."),
        "pilot.oxygen.low" => ("Ossigeno basso", "Ossigeno del pilota sotto la soglia mentre è a piedi o in EVA."),
        "pilot.health.low" => ("Salute bassa", "Salute del pilota sotto la soglia mentre è a piedi o in EVA."),
        "combat.weapons_not_ready" => ("Armi non pronte", "Nessuna arma pronta al fuoco in modalità Combat."),
        "combat.countermeasures_empty" => ("Contromisure esaurite", "Decoy o noise esauriti in modalità Combat."),
        _ => return None,
    })
}

/// Returns a copy of the rule pack with titles/descriptions in the Host's current language.
pub fn localized_rules(rules: &[RuleConfig]) -> Vec<RuleConfig> {
    let italian = crate::i18n::italian();
    rules
        .iter()
        .map(|rule| {
            let mut copy = rule.clone();
            if italian {
                if let Some((title, description)) = italian_rule_text(&rule.id) {
                    copy.title = title.to_owned();
                    copy.description = description.to_owned();
                }
            }
            copy
        })
        .collect()
}

/// Keeps only the editable fields from `incoming`, using the default pack as the authority for
/// identity, titles and fixed metadata. Numeric values are clamped to safe ranges.
pub fn sanitize_rule(incoming: &RuleConfig) -> Result<RuleConfig, String> {
    let defaults = default_rules();
    let base = defaults
        .iter()
        .find(|r| r.id == incoming.id)
        .ok_or_else(|| crate::lfmt!("unknown rule: {}", "regola sconosciuta: {}", incoming.id))?;
    let mut out = base.clone();
    out.enabled = incoming.enabled;

    if base.kind == "threshold" {
        let warning = incoming
            .warning_threshold
            .or(base.warning_threshold)
            .unwrap_or(0.25)
            .clamp(0.01, 1.0);
        let critical = incoming
            .critical_threshold
            .or(base.critical_threshold)
            .unwrap_or(0.10)
            .clamp(0.0, warning);
        let hysteresis = incoming
            .hysteresis
            .or(base.hysteresis)
            .unwrap_or(0.05)
            .clamp(0.0, 0.25);
        out.warning_threshold = Some(round3(warning));
        out.critical_threshold = Some(round3(critical));
        out.hysteresis = Some(round3(hysteresis));
    }

    out.enter_delay_ms = incoming.enter_delay_ms.min(10_000);
    out.reminder_secs = incoming.reminder_secs.min(3_600);
    out.contexts = CONTEXTS
        .iter()
        .filter(|ctx| incoming.contexts.iter().any(|c| c == *ctx))
        .map(|ctx| (*ctx).to_owned())
        .collect();
    out.notify = NotifyConfig {
        sound: incoming.notify.sound,
        vibration: incoming.notify.vibration,
        tts: incoming.notify.tts,
        repeat_audio: incoming.notify.repeat_audio,
    };
    Ok(out)
}

/// Merges persisted rules with the default pack: saved values win for known ids, new default
/// rules are added automatically.
pub fn merge_saved(saved: &[RuleConfig]) -> Vec<RuleConfig> {
    default_rules()
        .into_iter()
        .map(|default| {
            saved
                .iter()
                .find(|s| s.id == default.id)
                .and_then(|s| sanitize_rule(s).ok())
                .unwrap_or(default)
        })
        .collect()
}

fn round3(v: f32) -> f32 {
    (v * 1000.0).round() / 1000.0
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_pack_has_stable_ids() {
        let rules = default_rules();
        let ids: Vec<&str> = rules.iter().map(|r| r.id.as_str()).collect();
        assert_eq!(ids.len(), 14);
        assert!(ids.contains(&"fuel.h2.low"));
        assert!(ids.contains(&"shield.disabled"));
        assert!(ids.contains(&"threat.missile"));
    }

    #[test]
    fn sanitize_clamps_thresholds_and_contexts() {
        let mut r = default_rules().into_iter().next().unwrap();
        r.warning_threshold = Some(0.01);
        r.critical_threshold = Some(0.9);
        r.hysteresis = Some(2.0);
        r.contexts = vec!["bogus".into(), "combat".into(), "combat".into()];
        r.enter_delay_ms = 99_999;
        let s = sanitize_rule(&r).unwrap();
        assert_eq!(s.warning_threshold, Some(0.01));
        assert_eq!(s.critical_threshold, Some(0.01));
        assert_eq!(s.hysteresis, Some(0.25));
        assert_eq!(s.contexts, vec!["combat"]);
        assert_eq!(s.enter_delay_ms, 10_000);
        assert_eq!(s.title, "Hydrogen fuel");
    }

    #[test]
    fn sanitize_rejects_unknown_ids() {
        let mut r = default_rules().into_iter().next().unwrap();
        r.id = "made.up".into();
        assert!(sanitize_rule(&r).is_err());
    }
}
