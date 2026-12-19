package gg.starpanels.app.ui.screens

import gg.starpanels.app.ui.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.ShipInfo
import gg.starpanels.app.data.UiState
import gg.starpanels.app.data.WeaponItemInfo
import gg.starpanels.app.data.WeaponsInfo
import gg.starpanels.app.data.WeaponsSettingsInfo
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.EmptyTelemetryPanel
import gg.starpanels.app.ui.components.Eyebrow
import gg.starpanels.app.ui.components.Kicker
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.SegOption
import gg.starpanels.app.ui.components.Segmented
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.components.ratioOrDash
import gg.starpanels.app.ui.percentInt
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.theme.MonoFamily
import java.util.Locale

@Composable
fun WeaponsScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ship = snap?.ship
    val weapons = snap?.weapons
    if (snap == null || ship == null || weapons == null) {
        EmptyTelemetryPanel(
            title = t("Weapons unavailable"),
            detail = t("The weapons block comes from the game when weapon controls are available in your current seat."),
            modifier = modifier,
        )
        return
    }
    val ctx = ActionContext(state)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            WeaponsListCard(weapons, Modifier.fillMaxWidth().weight(1.08f))
            WeaponsSettingsCard(weapons.settings, weapons.presetName, ctx, onCommand, Modifier.fillMaxWidth().weight(1.42f))
        }
        Column(Modifier.width(296.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            CountermeasuresCard(weapons, Modifier.fillMaxWidth().weight(1.0f))
            IntegrityCard(ship, Modifier.fillMaxWidth().weight(0.92f))
            ApiLimitsCard(Modifier.fillMaxWidth().weight(0.90f))
        }
    }
}

@Composable
private fun WeaponsListCard(weapons: WeaponsInfo, modifier: Modifier = Modifier) {
    val total = weapons.items.size
    val ready = weapons.items.count { it.readyToFire }
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(t("Weapon group"))
                    Spacer(Modifier.width(10.dp))
                    Chip(weapons.presetName.ifBlank { EM_DASH }, tone = AvTone.OK, dot = true)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$ready / $total",
                        style = AvType.number.copy(fontSize = 35.sp, lineHeight = 33.sp, color = if (ready == 0 && total > 0) Av.Warn else Av.Text),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        t("ready\\nto fire"),
                        style = AvType.mono.copy(fontSize = 7.3.sp, color = Av.Dim, lineHeight = 9.sp, letterSpacing = 0.4.sp),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Column(Modifier.fillMaxSize()) {
                weapons.items.forEachIndexed { index, item ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
                    WeaponRow(index = index + 1, item = item, modifier = Modifier.weight(1f))
                }
                if (weapons.items.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(t("No weapons mounted or no weapon data available."), style = AvType.body, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeaponRow(index: Int, item: WeaponItemInfo, modifier: Modifier = Modifier) {
    val status = when {
        item.readyToFire -> t("READY") to AvTone.OK
        !item.isPowered -> t("SPENT") to AvTone.NEUTRAL
        else -> t("NOT READY") to AvTone.WARN
    }
    val sub = buildList {
        add(if (item.isPowered) "alimentata" else "spenta")
        add(if (item.containedInPreset) t("in preset") else t("out of preset"))
    }.joinToString(" · ").uppercase(Locale.ITALIAN)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            String.format(Locale.US, "%02d", index),
            style = AvType.mono.copy(fontSize = 8.5.sp, color = Av.Dim, letterSpacing = 0.5.sp),
            modifier = Modifier.width(24.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                item.name.ifBlank { t("Unnamed weapon") },
                style = AvType.rowTitle.copy(fontSize = 21.sp, letterSpacing = 0.75.sp, color = if (item.isPowered) Av.Text else Av.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(sub, style = AvType.mono.copy(fontSize = 7.8.sp, color = Av.Dim, letterSpacing = 0.45.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (item.readyToFire) Av.Ok else if (!item.isPowered) Av.Dim else Av.Warn))
            Spacer(Modifier.width(6.dp))
            Text(status.first, style = AvType.button.copy(fontSize = 8.3.sp, letterSpacing = 0.95.sp, color = status.second.color()), maxLines = 1)
        }
    }
}

@Composable
private fun WeaponsSettingsCard(
    s: WeaponsSettingsInfo,
    presetName: String,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow(t("Sight and fire settings"))
                Kicker(t("state from telemetry · tap to change"))
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingCell("Gimbal", t("locked / free"), Modifier.weight(1f).fillMaxHeight()) {
                        BinarySetting(
                            firstLabel = t("LOCKED"), secondLabel = t("FREE"),
                            firstSelected = s.gimbalsLocked,
                            firstAction = "v_weapon_gimbals_state_set_locked",
                            secondAction = "v_weapon_gimbals_state_set_unlocked",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                    SettingCell(t("Staggered fire"), "staggered fire", Modifier.weight(1f).fillMaxHeight()) {
                        OnOffSetting(
                            on = s.staggeredFire,
                            onAction = "v_weapon_staggered_fire_on",
                            offAction = "v_weapon_staggered_fire_off",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingCell(t("Lead pips"), "lead / lag", Modifier.weight(1f).fillMaxHeight()) {
                        BinarySetting(
                            firstLabel = "LEAD", secondLabel = "LAG",
                            firstSelected = !s.useLagPips,
                            firstAction = "v_weapon_pip_set_lead",
                            secondAction = "v_weapon_pip_set_lag",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                    SettingCell(t("Fading pips"), "fading pips", Modifier.weight(1f).fillMaxHeight()) {
                        OnOffSetting(
                            on = s.useFadingPips,
                            onAction = "v_weapon_pip_fade_on",
                            offAction = "v_weapon_pip_fade_off",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingCell(t("Pip combination"), t("combined / single"), Modifier.weight(1f).fillMaxHeight()) {
                        BinarySetting(
                            firstLabel = t("COMBINED"), secondLabel = t("SINGLE"),
                            firstSelected = !s.useSinglePips,
                            firstAction = "v_weapon_pip_combination_type_set_combined_weapon_group",
                            secondAction = "v_weapon_pip_combination_type_set_single",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                    SettingCell(t("Precision lines"), "precision lines", Modifier.weight(1f).fillMaxHeight()) {
                        OnOffSetting(
                            on = s.precisionLines,
                            onAction = "v_weapon_pip_prec_line_on",
                            offAction = "v_weapon_pip_prec_line_off",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingCell(t("Magnified UI"), "magnified ui", Modifier.weight(1f).fillMaxHeight()) {
                        OnOffSetting(
                            on = s.magnifiedUi,
                            onAction = "v_weapon_ui_scale_on",
                            offAction = "v_weapon_ui_scale_off",
                            ctx = ctx, onCommand = onCommand,
                        )
                    }
                    SettingCell(t("Active preset"), t("read from ship"), Modifier.weight(1f).fillMaxHeight()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(27.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Av.OkSoft)
                                .border(1.dp, Av.OkLine, RoundedCornerShape(2.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                presetName.ifBlank { EM_DASH }.uppercase(Locale.ITALIAN),
                                style = AvType.button.copy(fontSize = 8.4.sp, letterSpacing = 0.9.sp, color = Av.Ok),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingCell(
    label: String,
    detail: String,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = AvType.cardTitle.copy(fontSize = 18.sp, letterSpacing = 0.85.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            Text(detail, style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.2.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        control()
    }
}

@Composable
private fun BinarySetting(
    firstLabel: String,
    secondLabel: String,
    firstSelected: Boolean,
    firstAction: String,
    secondAction: String,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
) {
    Segmented(
        options = listOf(
            SegOption(firstLabel, selected = firstSelected, enabled = ctx.enabled(firstAction), tone = AvTone.OK, onClick = { onCommand(firstAction, null) }),
            SegOption(secondLabel, selected = !firstSelected, enabled = ctx.enabled(secondAction), tone = AvTone.OK, onClick = { onCommand(secondAction, null) }),
        ),
        modifier = Modifier.fillMaxWidth(),
        height = 27.dp,
    )
}

@Composable
private fun OnOffSetting(
    on: Boolean,
    onAction: String,
    offAction: String,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
) {
    Segmented(
        options = listOf(
            SegOption("OFF", selected = !on, enabled = ctx.enabled(offAction), tone = AvTone.NEUTRAL, onClick = { onCommand(offAction, null) }),
            SegOption("ON", selected = on, enabled = ctx.enabled(onAction), tone = AvTone.OK, onClick = { onCommand(onAction, null) }),
        ),
        modifier = Modifier.fillMaxWidth(),
        height = 27.dp,
    )
}

@Composable
private fun CountermeasuresCard(weapons: WeaponsInfo, modifier: Modifier = Modifier) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Countermeasures"))
                Chip(t("Read only"), tone = AvTone.NEUTRAL)
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth()) {
                CounterBlock(
                    label = "DECOY", sub = "flare · IR", count = weapons.decoy,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.width(1.dp).fillMaxHeight().background(Av.Line).padding(vertical = 2.dp))
                CounterBlock(
                    label = "NOISE", sub = "chaff · radar", count = weapons.noise,
                    modifier = Modifier.weight(1f).padding(start = 14.dp),
                )
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CounterBlock(label: String, sub: String, count: Int?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = AvType.cardTitle.copy(fontSize = 18.sp, letterSpacing = 0.9.sp))
            Spacer(Modifier.width(6.dp))
            Text(sub.uppercase(), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim), maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            count?.let { String.format(Locale.US, "%02d", it.coerceAtLeast(0)) } ?: EM_DASH,
            style = AvType.number.copy(fontSize = 50.sp, lineHeight = 46.sp, color = if (count == 0) Av.Crit else Av.Text),
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val lit = (count ?: 0).coerceIn(0, 8)
            repeat(8) { index ->
                Box(
                    Modifier
                        .width(11.dp)
                        .height(4.dp)
                        .background(if (index < lit) Av.Ok else Color(0x14FFFFFF))
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(t("rounds in pods"), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.3.sp), maxLines = 1)
    }
}

@Composable
private fun IntegrityCard(ship: ShipInfo, modifier: Modifier = Modifier) {
    val power = ship.power
    val h2 = ship.flight?.instruments?.h2Fuel
    val boost = ship.flight?.instruments?.boostReserves
    val shieldsOn = power?.shieldsOn
    val h2Tone = when {
        h2 == null -> AvTone.NEUTRAL
        h2 <= 0.10f -> AvTone.CRIT
        h2 <= 0.25f -> AvTone.WARN
        else -> AvTone.OK
    }
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Integrity"))
                Kicker("sintesi")
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth()) {
                IntegrityCell(t("Shields"), "generatori", when (shieldsOn) { true -> "ON"; false -> "OFF"; null -> EM_DASH }, if (shieldsOn == false) Av.Crit else if (shieldsOn == true) Av.Ok else Av.Dim, Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(42.dp).background(Av.Line))
                IntegrityCell(t("Hull"), t("integrity"), ratioOrDash(ship.health), Av.Text, Modifier.weight(1f).padding(start = 12.dp))
            }
            Spacer(Modifier.height(7.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth()) {
                IntegrityCell("H2", "idrogeno", ratioOrDash(h2), if (h2Tone == AvTone.CRIT) Av.Crit else if (h2Tone == AvTone.WARN) Av.Warn else if (h2Tone == AvTone.NEUTRAL) Av.Dim else Av.Ok, Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(38.dp).background(Av.Line))
                IntegrityCell("Boost", "riserva", ratioOrDash(boost), if (boost == null) Av.Dim else if (ship.flight?.instruments?.boostCritical == true) Av.Crit else Av.Ok, Modifier.weight(1f).padding(start = 12.dp))
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun IntegrityCell(label: String, sub: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label.uppercase(), style = AvType.button.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp, color = Av.Muted), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(sub, style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim), maxLines = 1)
        }
        Text(value, style = AvType.cardTitle.copy(fontSize = 25.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium, color = valueColor), maxLines = 1)
    }
}

@Composable
private fun ApiLimitsCard(modifier: Modifier = Modifier) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = Av.Info, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(7.dp))
                Eyebrow(t("API boundaries"), color = Av.Info)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                t("Firing, deploying decoys/noise and changing the weapon group are not exposed by the game telemetry service. ") +
                    t("Here you can read state and countermeasures and change the sight configuration; use the game controls to open fire."),
                style = AvType.body.copy(fontSize = 10.2.sp, lineHeight = 14.5.sp, color = Av.Text2),
            )
        }
    }
}
