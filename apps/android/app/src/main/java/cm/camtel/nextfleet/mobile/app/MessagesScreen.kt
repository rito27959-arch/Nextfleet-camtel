package cm.camtel.nextfleet.mobile.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.domain.chat.Chat
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Models
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Messagerie : liste avec recherche, conversations confidentielles (seuls les participants les lisent — contrôle du
 * serveur et du noyau métier), fond mat, bulles à coins asymétriques, autocollants NexFleet, émojis rapides, envoi idempotent.
 */
@Composable
fun MessagesScreen(open: String?, onOpen: (String?) -> Unit, onHome: () -> Unit = {}, seed: List<Models.Conversation>? = null, initialQuery: String = "") {
    val motion = motionOn()
    AnimatedContent(open, transitionSpec = {
        if (!motion) fadeIn(androidx.compose.animation.core.snap()) togetherWith fadeOut(androidx.compose.animation.core.snap())
        else if (targetState != null) (slideInHorizontally(NfMotion.standard()) { it / 3 } + fadeIn(NfMotion.fade())) togetherWith fadeOut(NfMotion.fade())
        else (slideInHorizontally(NfMotion.standard()) { -it / 4 } + fadeIn(NfMotion.fade())) togetherWith (slideOutHorizontally(NfMotion.standard()) { it / 3 } + fadeOut(NfMotion.fade()))
    }, label = "messages") { id ->
        if (id == null) ConversationList(onOpen, onHome, seed, initialQuery) else ThreadView(id) { onOpen(null) }
    }
}

@Composable
private fun ConversationList(onOpen: (String?) -> Unit, onHome: () -> Unit, seed: List<Models.Conversation>?, initialQuery: String) {
    val c = Nf.colors
    val session = NexFleetApp.get().session()
    var list by remember { mutableStateOf(seed) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var query by remember { mutableStateOf(initialQuery) }
    var tick by remember { mutableIntStateOf(0) }
    if (seed == null) LaunchedEffect(tick) {
        while (true) {
            io { it.conversations() }.onSuccess { list = it.toList(); error = null }.onFailure { if (list == null) error = it }
            delay(10_000)
        }
    }
    val shown = list.orEmpty().filter { cv -> query.isBlank() || (cv.title + " " + (cv.lastBody ?: "")).contains(query.trim(), ignoreCase = true) }
    val unread = list.orEmpty().sumOf { it.unread }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.s5, end = Space.s5, bottom = barClearance())) {
        item {
            val refusedView = error?.etat() == cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.AccesRefuse
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Column(Modifier.statusBarsPadding().padding(top = Space.s4, bottom = Space.s4)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!refusedView) Text(if (unread > 0) "$unread non lu" + (if (unread > 1) "s" else "") else "Tout est lu", style = Nf.type.label,
                        color = c.textSecondary, modifier = Modifier.weight(1f))
                    else Spacer(Modifier.weight(1f))
                    // GPS visible partout pendant une mission
                    if (cm.camtel.nextfleet.mobile.tracking.TrackingState.of(ctx).active()) StatusChip(Statut.CONFORME, "GPS actif")
                }
                Text("Messages", style = Nf.type.headline, color = c.textPrimary)
                if (!refusedView) {
                Spacer(Modifier.height(Space.s4))
                Row(Modifier.fillMaxWidth().heightIn(min = Target.standard).clip(PillShape).background(c.surfaceSunken).padding(horizontal = Space.s4),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(IconSize.md))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Rechercher une conversation", style = Nf.type.body, color = c.textTertiary)
                        BasicTextField(query, { query = it }, singleLine = true, textStyle = Nf.type.body.copy(color = c.textPrimary),
                            cursorBrush = SolidColor(c.focus), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Rechercher" })
                    }
                }
                Row(Modifier.padding(top = Space.s3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Fx(FxIcons.lock, IconSize.md)
                    Text("Chaque conversation n'est lue que par ses participants.", style = Nf.type.caption, color = c.textSecondary)
                }
                }
            }
        }
        error?.let { e ->
            item {
                val refused = e.etat() == cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.AccesRefuse
                EtatIllustre(e.etat(), vars = mapOf("code" to e.code(), "role" to (session?.let { roleLabel(it) } ?: "")),
                    onAction = if (refused) onHome else ({ error = null; tick++; Unit }))
            }
        }
        if (list == null && error == null) item { Loading() }
        if (list != null && shown.isEmpty()) item {
            if (query.isBlank()) EtatIllustre(cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.AucunMessage)
            else EtatIllustre(cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration.RechercheVide, vars = mapOf("requete" to query.trim()), onAction = { query = "" })
        }
        items(shown, key = { it.id }) { cv ->
            Row(Modifier.fillMaxWidth().padding(vertical = Space.s1).clip(RoundedCornerShape(Radius.lg))
                .background(if (cv.unread > 0) c.surface else Color.Transparent).pressable({ onOpen(cv.id) }, label = "Ouvrir ${cv.title}")
                .padding(Space.s3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                Avatar(cv.title, cv.kind, Target.field, cv.subtitle)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cv.title, style = Nf.type.title, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(cv.lastAt?.let { shortTime(it) } ?: "", style = Nf.type.caption, color = c.textSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val preview = Sticker.of(cv.lastBody)?.let { it.emoji + " Autocollant · " + it.label } ?: (cv.lastBody ?: cv.subtitle ?: "")
                        Text(preview, style = Nf.type.body, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (cv.unread > 0) {
                            Box(Modifier.padding(start = Space.s2).heightIn(min = IconSize.lg).clip(PillShape).background(c.actionAccent)
                                .padding(horizontal = Space.s2), contentAlignment = Alignment.Center) {
                                Text(cv.unread.toString(), color = c.actionOnAccent, style = Nf.type.label)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pastille de conversation : mission = indigo (emblème), atelier/véhicule = rose, autre = surface creuse. */
@Composable
fun Avatar(title: String, kind: Chat.Kind?, size: androidx.compose.ui.unit.Dp, subtitle: String? = null) {
    val c = Nf.colors
    val (bg, fg) = when (kind) {
        Chat.Kind.MISSION -> c.expressiveIndigo to c.expressiveOnIndigo
        // le rose est réservé aux tickets du conducteur : atelier, véhicule et autres en surface neutre
        else -> (if (LocalDark.current) c.surfaceElevated else c.surfaceSunken) to c.textPrimary
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(topStart = size / 2, topEnd = size / 2, bottomStart = size / 2, bottomEnd = Radius.sm)).background(bg),
        contentAlignment = Alignment.Center) {
        // mission : monogramme de la destination (« Yaoundé → Obala » → « OB ») ; sinon les initiales
        val dest = subtitle?.substringAfterLast('→', "")?.trim().orEmpty()
        val mark = if (kind == Chat.Kind.MISSION && dest.isNotEmpty()) dest.filter { it.isLetter() }.take(2).uppercase(Locale.FRANCE)
            else if (kind == Chat.Kind.SERVICE || kind == Chat.Kind.VEHICLE) title.filter { it.isLetter() }.take(2).uppercase(Locale.FRANCE)
            else initials(title)
        Text(mark.ifEmpty { "•" }, color = fg, style = if (size >= Target.field) Nf.type.titleLarge else Nf.type.title, maxLines = 1)
    }
}

private class Pending(val clientId: String, val body: String, val failed: Boolean)

private val QUICK = listOf("👍", "✅", "🚙", "⛽", "📍", "🙏", "⏱️", "🛠️", "😊", "👌")

@Composable
private fun ThreadView(id: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    var lines by remember { mutableStateOf<List<Models.ChatLine>>(emptyList()) }
    var pending by remember { mutableStateOf<List<Pending>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf<Chat.Kind?>(null) }
    var subtitle by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var turns by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf(false) }
    var seen by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()

    LaunchedEffect(id, tick) {
        io { r -> r.messages(id).also { runCatching { r.markRead(id) } } }.onSuccess {
            if (seen >= 0 && it.size > lines.size) turns++
            lines = it.toList()
            if (seen < 0) seen = it.size
        }
        io { r -> r.conversations().firstOrNull { it.id == id } }.onSuccess { cv -> title = cv?.title ?: ""; kind = cv?.kind; subtitle = cv?.subtitle }
    }
    LaunchedEffect(id) { while (true) { delay(5000); tick++ } }
    DisposableEffect(id) {
        val live = NexFleetApp.get().repository()?.messagesLive { conv -> if (conv == id) tick++ }
        onDispose { runCatching { live?.close() } }
    }
    val count = lines.size + pending.size
    LaunchedEffect(count) {
        delay(60)
        val n = listState.layoutInfo.totalItemsCount
        if (n > 0) listState.scrollToItem(n - 1)
    }
    fun send(p: Pending) {
        turns++
        scope.launch {
            io { it.send(id, p.clientId, p.body) }
                .onSuccess { pending = pending.filterNot { x -> x.clientId == p.clientId }; tick++ }
                .onFailure { pending = pending.map { x -> if (x.clientId == p.clientId) Pending(x.clientId, x.body, true) else x } }
        }
    }
    fun post(body: String) {
        val p = Pending(UUID.randomUUID().toString(), body, false)
        pending = pending + p
        send(p)
    }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        // en-tête mat
        Row(Modifier.fillMaxWidth().background(c.surface).statusBarsPadding().padding(horizontal = Space.s3, vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Retour", onClick = onBack)
            Avatar(title.ifBlank { "?" }, kind, Target.standard, subtitle)
            Column(Modifier.weight(1f)) {
                Text(title, style = Nf.type.title, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(IconSize.sm))
                    Text((subtitle?.let { "$it · " } ?: "") + "participants seulement",
                        style = Nf.type.caption, color = c.textSecondary)
                }
            }
        }
        // fond mat « papier creusé » (plus de motif décoratif)
        Box(Modifier.weight(1f).fillMaxWidth().background(c.surfaceSunken)) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(horizontal = Space.s3, vertical = Space.s3)) {
                var prevDay: LocalDate? = null
                lines.forEachIndexed { i, l ->
                    val day = l.at.atZone(DOUALA).toLocalDate()
                    if (day != prevDay) {
                        val label = if (day == LocalDate.now(DOUALA)) "Aujourd'hui" else DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE).format(day)
                        item(key = "d$i") { DayPill(label) }
                        prevDay = day
                    }
                    val prev = lines.getOrNull(i - 1)
                    val next = lines.getOrNull(i + 1)
                    val first = prev == null || prev.senderName != l.senderName || prev.mine != l.mine
                    val last = next == null || next.senderName != l.senderName || next.mine != l.mine
                    val fresh = seen in 0..i
                    item(key = "m${l.seq}") {
                        Message(l.body, l.mine, if (!l.mine && first) l.senderName else null, HOUR.format(l.at), if (l.mine) l.state else null,
                            failed = false, tail = last, fresh = fresh)
                    }
                }
                items(pending, key = { "p" + it.clientId }) { p ->
                    Message(p.body, true, null, if (p.failed) "Non envoyé · toucher pour réessayer" else "Envoi…", null, p.failed, tail = true, fresh = true) {
                        if (p.failed) { pending = pending.map { x -> if (x.clientId == p.clientId) Pending(x.clientId, x.body, false) else x }; send(p) }
                    }
                }
            }
        }
        // panneau d'autocollants et d'émojis
        AnimatedVisibility(panel, enter = expandVertically(NfMotion.standard()) + fadeIn(NfMotion.fade()),
            exit = shrinkVertically(NfMotion.standard()) + fadeOut(NfMotion.fade())) {
            Column(Modifier.fillMaxWidth().height(Target.driving * 3).clip(RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl)).background(c.surface)) {
                LazyRow(contentPadding = PaddingValues(horizontal = Space.s3, vertical = Space.s2), horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
                    items(QUICK) { e ->
                        Box(Modifier.size(Target.standard).clip(RoundedCornerShape(Radius.md)).pressable({ text += e }, label = "Ajouter $e"),
                            contentAlignment = Alignment.Center) { Text(e, style = Nf.type.title) }
                    }
                }
                LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(horizontal = Space.s2), modifier = Modifier.weight(1f)) {
                    items(Sticker.entries) { s ->
                        Box(Modifier.padding(Space.s1).clip(RoundedCornerShape(Radius.lg)).pressable({ panel = false; post(s.body) }, label = "Envoyer « ${s.label} »"),
                            contentAlignment = Alignment.Center) { StickerView(s, Target.driving - Space.s3, animate = true, showLabel = false) }
                    }
                }
            }
        }
        // saisie
        Row(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(Space.s3), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            RoundButton(Icons.Filled.Face, "Autocollants et émojis", bg = if (panel) c.actionAccentContainer else c.surfaceSunken,
                fg = if (panel) c.actionOnAccentContainer else c.textSecondary) { panel = !panel }
            Box(Modifier.weight(1f).heightIn(min = Target.standard).clip(RoundedCornerShape(Radius.xl)).background(c.surfaceSunken)
                .padding(horizontal = Space.s4, vertical = Space.s3), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text("Message", style = Nf.type.bodyLarge, color = c.textTertiary)
                BasicTextField(text, { text = it }, maxLines = 4, textStyle = Nf.type.bodyLarge.copy(color = c.textPrimary), cursorBrush = SolidColor(c.focus),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Message" })
            }
            val canSend = text.isNotBlank()
            RoundButton(Icons.AutoMirrored.Filled.Send, "Envoyer", bg = if (canSend) c.actionAccent else c.surfaceSunken,
                fg = if (canSend) c.actionOnAccent else c.textTertiary, enabled = canSend) { post(text.trim()); text = "" }
        }
    }
}

@Composable
private fun DayPill(label: String) {
    val c = Nf.colors
    Box(Modifier.fillMaxWidth().padding(vertical = Space.s3), contentAlignment = Alignment.Center) {
        Text(label, style = Nf.type.label, color = c.inverseText,
            modifier = Modifier.clip(PillShape).background(c.inverseSurface).padding(horizontal = Space.s3, vertical = Space.s1))
    }
}

/** Bulle : coins de 20 dp, petit coin (8 dp) côté expéditeur sur le dernier message d'un groupe. */
private fun bubbleShape(mine: Boolean, tail: Boolean) = RoundedCornerShape(
    topStart = Radius.lg, topEnd = Radius.lg,
    bottomEnd = if (mine && tail) Radius.sm else Radius.lg, bottomStart = if (!mine && tail) Radius.sm else Radius.lg,
)

@Composable
private fun Message(body: String, mine: Boolean, sender: String?, meta: String, state: Chat.DeliveryState?, failed: Boolean,
                    tail: Boolean, fresh: Boolean, onClick: (() -> Unit)? = null) {
    val c = Nf.colors
    val motion = motionOn()
    val appear = remember { Animatable(if (fresh && motion) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, NfMotion.standard()) }
    val ticks = when (state) { Chat.DeliveryState.LU -> " · lu ✓✓"; Chat.DeliveryState.DISTRIBUE -> " ✓✓"; Chat.DeliveryState.ENVOYE -> " ✓"; else -> "" }
    Column(Modifier.fillMaxWidth().padding(vertical = if (tail) Space.s1 else Space.s0)
        .graphicsLayer {
            val a = appear.value
            alpha = a.coerceIn(0f, 1f); translationY = (1f - a) * 36f; scaleX = 0.92f + 0.08f * a; scaleY = 0.92f + 0.08f * a
            transformOrigin = TransformOrigin(if (mine) 1f else 0f, 1f)
        }, horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val sticker = Sticker.of(body)
        if (sticker != null) {
            if (sender != null) Text(sender, style = Nf.type.label, color = c.actionAccent, modifier = Modifier.padding(start = Space.s3))
            StickerView(sticker, Target.driving * 2 - Space.s5, showLabel = false)
            Text(meta + ticks, color = c.inverseText, style = Nf.type.caption,
                modifier = Modifier.clip(PillShape).background(c.inverseSurface).padding(horizontal = Space.s2))
            return@Column
        }
        val (bg, fg, sub) = when {
            failed -> Triple(c.statusDangerContainer, c.statusDangerOnContainer, c.statusDangerOnContainer)
            mine -> Triple(c.actionAccent, c.actionOnAccent, c.actionOnAccent)
            else -> Triple(c.surface, c.textPrimary, c.textSecondary)
        }
        Column(Modifier.widthIn(max = Target.driving * 4).clip(bubbleShape(mine, tail)).background(bg)
            .let { if (onClick != null) it.pressable(onClick) else it }.padding(horizontal = Space.s4, vertical = Space.s2)) {
            if (sender != null) Text(sender, style = Nf.type.label, color = c.actionAccent)
            if (failed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
                StatusShape(Statut.ALERTE, c.statusDangerOnContainer, Modifier.size(IconSize.sm))
                Text("Alerte", style = Nf.type.label, color = fg)
            }
            Text(body, color = fg, style = Nf.type.bodyLarge)
            Text(meta + ticks, color = sub, style = Nf.type.caption, modifier = Modifier.align(Alignment.End))
        }
    }
}

private fun shortTime(at: java.time.Instant): String {
    val z = at.atZone(DOUALA)
    val today = LocalDate.now(DOUALA)
    return when (z.toLocalDate()) {
        today -> DateTimeFormatter.ofPattern("HH:mm").format(z)
        today.minusDays(1) -> "Hier"
        else -> DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE).format(z)
    }
}
