package app.aaps.ui.compose.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.aaps.core.interfaces.navigation.ElementType
import app.aaps.core.interfaces.plugin.PluginBase
import app.aaps.core.ui.CoreUiStrings
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.LABEL_MAX_FONT_SCALE
import app.aaps.core.ui.compose.LimitFontScale
import app.aaps.core.ui.compose.LocalClientRole
import app.aaps.core.ui.compose.icons.Pump
import app.aaps.core.ui.compose.navigation.NavigationRequest
import app.aaps.core.ui.compose.stringResource
import app.aaps.ui.UiStrings
import app.aaps.ui.compose.quickLaunch.QuickLaunchAction
import app.aaps.ui.compose.quickLaunch.QuickLaunchToolbar
import app.aaps.ui.compose.quickLaunch.ResolvedQuickLaunchItem

/**
 * The one bar at the bottom of the main screen: Treatments at the start, the quick launch items in the
 * middle, the buttons that show only when something needs attention, and Manage at the end.
 * Icons only. A long press shows the name.
 */
@Composable
fun MainNavigationBar(
    onManageClick: () -> Unit,
    onTreatmentClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** On a client, hide the mutating nav buttons (Treatments) until paired. Always true on master. */
    masterOrPairedClient: Boolean = true,
    quickLaunchItems: List<ResolvedQuickLaunchItem> = emptyList(),
    onQuickLaunchActionClick: (QuickLaunchAction) -> Unit = {},
    pumpSetupPlugin: PluginBase? = null,
    bgSetupPlugin: PluginBase? = null,
    bgQualityBadgeIcon: ImageVector? = null,
    bgQualityBadgeTint: Color = Color.Unspecified,
    bgQualityBadgeDescription: String? = null,
    objectivesSetupPlugin: PluginBase? = null,
    objectivesProgressText: String? = null,
    /**
     * What [objectivesProgressText] means, in words. The badge glyph "9/10" cannot be spoken (see
     * [badgeState]), so the progress has to arrive here already worded by the caller that owns the
     * two counts.
     */
    objectivesProgressDescription: String? = null,
    onNavigate: (NavigationRequest) -> Unit = {},
    permissionsMissing: Boolean = false,
    onPermissionsClick: () -> Unit = {},
    loopActionAvailable: Boolean = false,
    onLoopActionClick: () -> Unit = {}
) {
    // A client whose role cannot use what a button opens does not get the button: the master would refuse it.
    val role = LocalClientRole.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .height(56.dp)
                .padding(horizontal = AapsSpacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Treatment action button (opens bottom sheet) — hidden on an unpaired client (its bolus/carbs
            // ride the Client-Control channel and would be dropped); always shown on a master.
            if (masterOrPairedClient && role.allows(ElementType.TREATMENT.role)) {
                BarButton(
                    icon = Icons.Default.Fastfood,
                    label = stringResource(CoreUiStrings.treatments),
                    onClick = onTreatmentClick
                )
            }

            if (quickLaunchItems.isNotEmpty()) {
                QuickLaunchToolbar(
                    items = quickLaunchItems,
                    onActionClick = onQuickLaunchActionClick,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }

            // Pump setup (visible only when pump not initialized and has compose content)
            if (pumpSetupPlugin != null) {
                val label = pumpSetupPlugin.pluginDescription.pluginName?.let { stringResource(it) } ?: pumpSetupPlugin.name
                BarButton(
                    icon = pumpSetupPlugin.pluginDescription.icon ?: Pump,
                    label = label,
                    onClick = { onNavigate(NavigationRequest.Plugin(pumpSetupPlugin::class.simpleName.orEmpty())) },
                    modifier = Modifier.badgeState(stringResource(UiStrings.a11y_badge_attention)),
                    badge = { Badge { Text("!") } }
                )
            }

            // BG source shortcut (visible when BG quality check reports FLAT or DOUBLED)
            val bgIcon = bgSetupPlugin?.pluginDescription?.icon
            if (bgSetupPlugin != null && bgIcon != null) {
                val label = bgSetupPlugin.pluginDescription.pluginName?.let { stringResource(it) } ?: bgSetupPlugin.name
                BarButton(
                    icon = bgIcon,
                    label = label,
                    onClick = { onNavigate(NavigationRequest.Plugin(bgSetupPlugin::class.simpleName.orEmpty())) },
                    // The quality problem, or a bare "action needed" when the badge is only an exclamation mark.
                    modifier = Modifier.badgeState(bgQualityBadgeDescription ?: stringResource(UiStrings.a11y_badge_attention)),
                    badge = {
                        if (bgQualityBadgeIcon != null) {
                            Badge(containerColor = Color.Transparent) {
                                Icon(
                                    imageVector = bgQualityBadgeIcon,
                                    // Decorative here: its meaning is on the item as a state above.
                                    contentDescription = null,
                                    tint = bgQualityBadgeTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Badge { Text("!") }
                        }
                    }
                )
            }

            // Objectives progress (visible while any objective is not yet accomplished)
            val objectivesIcon = objectivesSetupPlugin?.pluginDescription?.icon
            if (objectivesSetupPlugin != null && objectivesIcon != null) {
                val label = objectivesSetupPlugin.pluginDescription.pluginName?.let { stringResource(it) } ?: objectivesSetupPlugin.name
                BarButton(
                    icon = objectivesIcon,
                    label = label,
                    onClick = { onNavigate(NavigationRequest.Plugin(objectivesSetupPlugin::class.simpleName.orEmpty())) },
                    // "9 of 10 done", so a blind user hears why this button is on the screen at all.
                    modifier = Modifier.badgeState(objectivesProgressDescription ?: stringResource(UiStrings.a11y_badge_attention)),
                    badge = {
                        Badge(
                            containerColor = AapsTheme.generalColors.statusWarning,
                            contentColor = Color.Black
                        ) {
                            // Over the icon, so it does not grow without limit with the system font
                            LimitFontScale(LABEL_MAX_FONT_SCALE) { Text(text = objectivesProgressText ?: "!") }
                        }
                    }
                )
            }

            // Loop accept action (visible only when AAPS has a pending suggestion in open loop)
            if (loopActionAvailable) {
                BarButton(
                    icon = Icons.Default.PlayCircle,
                    label = stringResource(UiStrings.loop_accept_nav_label),
                    onClick = onLoopActionClick,
                    // A green dot: a suggestion is waiting.
                    modifier = Modifier.badgeState(stringResource(UiStrings.a11y_badge_attention)),
                    badge = { Badge(containerColor = AapsTheme.generalColors.statusNormal) }
                )
            }

            // Permissions (visible only when some are missing)
            if (permissionsMissing) {
                BarButton(
                    icon = Icons.Default.GppMaybe,
                    label = stringResource(UiStrings.permission_sheet_title),
                    onClick = onPermissionsClick,
                    modifier = Modifier.badgeState(stringResource(UiStrings.a11y_badge_attention)),
                    tint = MaterialTheme.colorScheme.error,
                    badge = { Badge() }
                )
            }

            // Manage action button (opens bottom sheet)
            BarButton(
                icon = Icons.Default.ManageAccounts,
                label = stringResource(CoreUiStrings.manage),
                onClick = onManageClick
            )
        }
    }
}

/**
 * One icon button of the bar. The name is the content description and shows as a tooltip on a long press.
 * [badge], when given, is drawn over the corner of the icon.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    badge: (@Composable BoxScope.() -> Unit)? = null
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        // Not an IconButton: it clips its content to a circle, which cut off the badges (the "9/10").
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(48.dp)
                .clickable(
                    onClick = onClick,
                    role = Role.Button,
                    interactionSource = null,
                    indication = ripple(bounded = false, radius = 24.dp)
                )
        ) {
            if (badge != null) {
                BadgedBox(badge = badge) {
                    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
                }
            } else {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/**
 * Speaks what a button's badge means, or changes nothing when there is no badge.
 *
 * A badge glyph such as "9/10" or a bare dot does not tell a screen reader user why the button is
 * there, so the meaning is given in words as a [stateDescription] on the button. A state, not a content
 * description, so the name of the button is not changed or read twice.
 */
private fun Modifier.badgeState(state: String?): Modifier =
    if (state != null) semantics { stateDescription = state } else this
