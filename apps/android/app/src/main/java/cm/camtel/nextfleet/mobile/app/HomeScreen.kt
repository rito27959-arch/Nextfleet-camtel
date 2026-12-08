package cm.camtel.nextfleet.mobile.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.domain.security.Permission
import cm.camtel.nextfleet.mobile.data.Session

enum class Tab(val label: String, val icon: ImageVector) {
    MISSIONS("Missions", Icons.AutoMirrored.Filled.List),
    DRIVE("Conduite", Icons.Filled.LocationOn),
    MESSAGES("Messages", Icons.Filled.Email),
    ASSISTANT("Assistant", Icons.Filled.Star),
    PROFILE("Profil", Icons.Filled.Person),
}

/**
 * Accueil : contenu plein écran et barre d'onglets flottante en VERRE DÉPOLI (le contenu qui défile dessous est
 * réellement flouté, Android 12+), indicateur qui glisse en ressort. L'onglet Assistant n'apparaît que pour les
 * profils autorisés à l'interroger.
 */
@Composable
fun HomeScreen(
    session: Session, tab: Tab, onTab: (Tab) -> Unit, openThread: String?, onOpenThread: (String?) -> Unit,
    onLogout: () -> Unit, onReplayOnboarding: () -> Unit, demoDrive: Boolean, autoStart: Boolean = false, initialFuel: FuelMode? = null,
) {
    var fuel by remember { mutableStateOf<Pair<FuelMode, String?>?>(initialFuel?.let { it to null }) }
    var done by remember { mutableStateOf<String?>(null) }
    val tabs = Tab.entries.filter { it != Tab.ASSISTANT || session.can(Permission.ASSISTANT_USE) }
    val current = if (tab in tabs) tab else Tab.MISSIONS
    val backdrop = rememberBackdrop()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
            AnimatedContent(current, transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))) togetherWith fadeOut(tween(120))
            }, label = "tab") { t ->
                when (t) {
                    Tab.MISSIONS -> MissionsScreen(session, onDrive = { onTab(Tab.DRIVE) }, onThread = { onOpenThread(it); onTab(Tab.MESSAGES) }, autoStart = autoStart,
                        onFuel = { m, reg -> fuel = m to reg })
                    Tab.DRIVE -> DriveScreen(demoDrive)
                    Tab.MESSAGES -> MessagesScreen(openThread, onOpenThread)
                    Tab.ASSISTANT -> AssistantScreen()
                    Tab.PROFILE -> ProfileScreen(session, onLogout, onReplayOnboarding)
                }
            }
        }
        TabBar(tabs, current, onTab, dark = current == Tab.DRIVE, backdrop = backdrop, modifier = Modifier.align(Alignment.BottomCenter))
        AnimatedVisibility(fuel != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            val f = fuel
            if (f != null) FuelScreen(f.first, f.second) { msg -> fuel = null; done = msg }
        }
    }
    done?.let { msg ->
        AlertDialog(onDismissRequest = { done = null }, confirmButton = { TextButton({ done = null }) { Text("OK") } },
            title = { Text("C'est fait") }, text = { Text(msg) })
    }
}

@Composable
private fun TabBar(tabs: List<Tab>, current: Tab, onTab: (Tab) -> Unit, dark: Boolean, backdrop: Backdrop, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(33.dp)
    Box(modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(66.dp)
        .shadow(22.dp, shape, ambientColor = Color(0x550A285A), spotColor = Color(0x550A285A))) {
        GlassBackground(backdrop, shape, if (dark) Color(0x990A1426) else Color(0xA6FFFFFF), Modifier.matchParentSize(),
            edge = if (dark) Color(0x3378B4FF) else Color(0x66FFFFFF))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = maxWidth / tabs.size
            val x by animateDpAsState(w * tabs.indexOf(current).coerceAtLeast(0), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "indicator")
            Box(Modifier.offset(x = x).width(w).fillMaxHeight().padding(6.dp).clip(RoundedCornerShape(27.dp))
                .background(if (dark) Color(0x402B8CF0) else Nf.Blue.copy(alpha = 0.12f)))
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { t ->
                    val on = t == current
                    val color = when {
                        on && dark -> Nf.SkySoft
                        on -> Nf.Blue
                        dark -> Color(0xFFA9BCD8)
                        else -> Color(0xFF3E4C63)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().pressable({ onTab(t) }), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Icon(t.icon, contentDescription = t.label, tint = color, modifier = Modifier.size(24.dp))
                        Text(t.label, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}
