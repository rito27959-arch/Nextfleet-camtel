package cm.camtel.nextfleet.mobile.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cm.camtel.nextfleet.domain.chat.Chat
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Models
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val DLA = ZoneId.of("Africa/Douala")
private val HM = DateTimeFormatter.ofPattern("HH:mm").withZone(DLA)

/**
 * Messagerie, inspirée de Telegram (GPL, voir TgWallpaper.kt) : en-têtes en verre dépoli au-dessus du contenu qui
 * défile, recherche, fond animé à quatre couleurs qui tourne à chaque message, bulles à queue, autocollants animés
 * NexFleet, émojis rapides, arrivée des messages en ressort.
 */
@Composable
fun MessagesScreen(open: String?, onOpen: (String?) -> Unit) {
    AnimatedContent(open, transitionSpec = {
        if (targetState != null) (slideInHorizontally { it / 3 } + fadeIn(tween(200))) togetherWith fadeOut(tween(120))
        else (slideInHorizontally { -it / 4 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally { it / 3 } + fadeOut(tween(150)))
    }, label = "messages") { id ->
        if (id == null) ConversationList(onOpen) else ThreadView(id) { onOpen(null) }
    }
}

@Composable
private fun ConversationList(onOpen: (String?) -> Unit) {
    var list by remember { mutableStateOf<List<Models.Conversation>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val backdrop = rememberBackdrop()
    LaunchedEffect(Unit) {
        while (true) {
            io { it.conversations() }.onSuccess { list = it.toList(); error = null }.onFailure { if (list == null) error = it.readable() }
            delay(10_000)
        }
    }
    val shown = list.orEmpty().filter { c ->
        query.isBlank() || (c.title + " " + (c.lastBody ?: "")).contains(query.trim(), ignoreCase = true)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().backdropSource(backdrop), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 150.dp, bottom = 120.dp)) {
            error?.let { e -> item { Text(e, color = Nf.RedText, modifier = Modifier.padding(8.dp)) } }
            if (list == null && error == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = Nf.Blue) } }
            if (list != null && shown.isEmpty()) item {
                Text(if (query.isBlank()) "Aucune conversation." else "Aucun résultat pour « $query ».",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
            }
            items(shown, key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).pressable({ onOpen(c.id) }).padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(c.title, c.kind, 54)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(c.lastAt?.let { shortTime(it) } ?: "", style = MaterialTheme.typography.bodySmall,
                                color = if (c.unread > 0) Nf.Blue else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val preview = Sticker.of(c.lastBody)?.let { it.emoji + " Autocollant · " + it.label } ?: (c.lastBody ?: c.subtitle ?: "")
                            Text(preview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, modifier = Modifier.weight(1f))
                            if (c.unread > 0) {
                                Box(Modifier.padding(start = 8.dp).size(24.dp).clip(CircleShape).background(Nf.primary), contentAlignment = Alignment.Center) {
                                    Text(c.unread.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(start = 80.dp).height(1.dp).background(Nf.Separator))
            }
        }
        // en-tête en verre dépoli : titre et recherche, le contenu défile dessous
        GlassBox(backdrop, RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp), MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
            Modifier.fillMaxWidth(), edge = Color(0x140A1B33)) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 18.dp).padding(top = 10.dp, bottom = 14.dp)) {
                Text("Messages", style = MaterialTheme.typography.headlineLarge)
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(42.dp).clip(RoundedCornerShape(21.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    TextField(query, { query = it }, placeholder = { Text("Rechercher") }, singleLine = true, modifier = Modifier.weight(1f),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                }
            }
        }
    }
}

@Composable
fun Avatar(title: String, kind: Chat.Kind?, size: Int = 46) {
    val brush = when (kind) {
        Chat.Kind.MISSION -> Brush.linearGradient(listOf(Color(0xFF5CC8FF), Nf.Blue))
        Chat.Kind.SERVICE, Chat.Kind.VEHICLE -> Brush.linearGradient(listOf(Color(0xFFFFAA5C), Color(0xFFE8692A)))
        else -> Brush.linearGradient(listOf(Color(0xFF8B7CFF), Color(0xFF5B3FD6)))
    }
    val initials = title.split(' ', '·', '-').filter { it.isNotBlank() && it[0].isLetter() }.take(2).joinToString("") { it.take(1) }.uppercase(Locale.FRANCE)
    Box(Modifier.size(size.dp).clip(CircleShape).background(brush), contentAlignment = Alignment.Center) {
        if (kind == Chat.Kind.MISSION) Emblem((size * 0.58f).dp)
        else Text(initials.ifEmpty { "•" }, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

private class Pending(val clientId: String, val body: String, val failed: Boolean)

private val QUICK = listOf("👍", "✅", "🚙", "⛽", "📍", "🙏", "⏱️", "🛠️", "😊", "👌")

@Composable
private fun ThreadView(id: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var lines by remember { mutableStateOf<List<Models.ChatLine>>(emptyList()) }
    var pending by remember { mutableStateOf<List<Pending>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var turns by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf(false) }
    var seen by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()
    val backdrop = rememberBackdrop()

    LaunchedEffect(id, tick) {
        io { r -> r.messages(id).also { runCatching { r.markRead(id) } } }.onSuccess {
            if (seen >= 0 && it.size > lines.size) turns++
            lines = it.toList()
            if (seen < 0) seen = it.size
        }
        io { r -> r.conversations().firstOrNull { it.id == id }?.title ?: "" }.onSuccess { title = it }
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
        if (n > 0) listState.animateScrollToItem(n - 1)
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

    Box(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
            ChatWallpaper(turns, Modifier.fillMaxSize())
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 110.dp, bottom = if (panel) 400.dp else 190.dp)) {
                var prevDay: LocalDate? = null
                lines.forEachIndexed { i, l ->
                    val day = l.at.atZone(DLA).toLocalDate()
                    if (day != prevDay) {
                        val label = if (day == LocalDate.now(DLA)) "Aujourd'hui" else DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE).format(day)
                        item(key = "d$i") { DayPill(label) }
                        prevDay = day
                    }
                    val prev = lines.getOrNull(i - 1)
                    val next = lines.getOrNull(i + 1)
                    val first = prev == null || prev.senderName != l.senderName || prev.mine != l.mine
                    val last = next == null || next.senderName != l.senderName || next.mine != l.mine
                    val fresh = seen in 0..i
                    item(key = "m${l.seq}") {
                        Message(l.body, l.mine, if (!l.mine && first) l.senderName else null, HM.format(l.at), if (l.mine) l.state else null,
                            failed = false, tail = last, fresh = fresh)
                    }
                }
                items(pending, key = { "p" + it.clientId }) { p ->
                    Message(p.body, true, null, if (p.failed) "Non envoyé · toucher pour réessayer" else "Envoi…", null, p.failed, tail = true, fresh = true) {
                        if (p.failed) { pending = pending.map { x -> if (x.clientId == p.clientId) Pending(x.clientId, x.body, false) else x }; send(p) }
                    }
                }
                item(key = "fin") { Box(Modifier.height(2.dp)) }
            }
        }
        // en-tête en verre au-dessus de la conversation
        GlassBox(backdrop, RoundedCornerShape(0.dp), MaterialTheme.colorScheme.surface.copy(alpha = 0.70f), Modifier.fillMaxWidth(), edge = Color(0x100A1B33)) {
            Row(Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).clip(CircleShape).pressable(onBack), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Nf.Blue)
                }
                Avatar(title.ifBlank { "?" }, Chat.Kind.MISSION, 40)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text("conversation de mission", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        // saisie flottante en verre + panneau d'autocollants
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp)) {
            AnimatedVisibility(panel, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                GlassBox(backdrop, RoundedCornerShape(28.dp), MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(206.dp), edge = Color(0x220A1B33)) {
                    Column {
                        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(QUICK) { e ->
                                Text(e, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).pressable({ text += e }).padding(6.dp))
                            }
                        }
                        LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.weight(1f)) {
                            items(Sticker.entries) { s ->
                                Box(Modifier.padding(4.dp).clip(RoundedCornerShape(16.dp)).pressable({ panel = false; post(s.body) }), contentAlignment = Alignment.Center) {
                                    StickerView(s, 58.dp, animate = true, showLabel = false)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassBox(backdrop, RoundedCornerShape(26.dp), MaterialTheme.colorScheme.surface.copy(alpha = 0.80f), Modifier.weight(1f), edge = Color(0x220A1B33)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.padding(start = 6.dp).size(40.dp).clip(CircleShape).pressable({ panel = !panel }), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Face, contentDescription = "Autocollants et émojis", tint = if (panel) Nf.Blue else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextField(text, { text = it }, placeholder = { Text("Message") }, modifier = Modifier.weight(1f), maxLines = 4,
                            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                    }
                }
                val canSend = text.isNotBlank()
                Box(Modifier.size(50.dp).shadow(if (canSend) 10.dp else 0.dp, CircleShape, spotColor = Nf.Blue).clip(CircleShape)
                    .background(if (canSend) Nf.primary else Brush.linearGradient(listOf(Color(0xFFC9D3E2), Color(0xFFC9D3E2))))
                    .pressable({ post(text.trim()); text = "" }, canSend), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun DayPill(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x55102A4A)).padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

/** Bulle à queue (dernier message d'un groupe), comme dans Telegram : coins de 18 dp, queue arrondie côté expéditeur. */
private fun bubbleShape(mine: Boolean, tail: Boolean) = GenericShape { size, _ ->
    val r = 18f * 2.75f
    val small = 6f * 2.75f
    val tw = if (tail) 8f * 2.75f else 0f
    val left = if (mine) 0f else tw
    val right = size.width - if (mine) tw else 0f
    addRoundRect(RoundRect(left, 0f, right, size.height,
        topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
        bottomRightCornerRadius = CornerRadius(if (mine && tail) small else r), bottomLeftCornerRadius = CornerRadius(if (!mine && tail) small else r)))
    if (tail) {
        val y = size.height
        if (mine) {
            moveTo(right - 2f, y - 26f); quadraticTo(right + 2f, y - 2f, size.width, y); quadraticTo(right - 10f, y + 1f, right - 22f, y - 4f); close()
        } else {
            moveTo(left + 2f, y - 26f); quadraticTo(left - 2f, y - 2f, 0f, y); quadraticTo(left + 10f, y + 1f, left + 22f, y - 4f); close()
        }
    }
}

@Composable
private fun Message(body: String, mine: Boolean, sender: String?, meta: String, state: Chat.DeliveryState?, failed: Boolean,
                    tail: Boolean, fresh: Boolean, onClick: (() -> Unit)? = null) {
    val appear = remember { Animatable(if (fresh && motionEnabled()) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)) }
    val ticks = when (state) { Chat.DeliveryState.LU -> "  ✓✓"; Chat.DeliveryState.DISTRIBUE -> "  ✓✓"; Chat.DeliveryState.ENVOYE -> "  ✓"; else -> "" }
    Column(Modifier.fillMaxWidth().padding(vertical = if (tail) 3.dp else 1.dp)
        .graphicsLayer {
            val a = appear.value
            alpha = a.coerceIn(0f, 1f); translationY = (1f - a) * 36f; scaleX = 0.92f + 0.08f * a; scaleY = 0.92f + 0.08f * a
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (mine) 1f else 0f, 1f)
        },
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val sticker = Sticker.of(body)
        if (sticker != null) {
            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                if (sender != null) Text(sender, style = MaterialTheme.typography.labelMedium, color = Nf.Blue, modifier = Modifier.padding(start = 10.dp))
                StickerView(sticker, 132.dp, showLabel = false)
                Text(meta + ticks, color = Color.White, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x55102A4A)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            return@Column
        }
        val shape = bubbleShape(mine, tail)
        val base = Modifier.widthIn(max = 300.dp).shadow(if (mine) 3.dp else 1.5.dp, shape, spotColor = Color(0x330A285A)).clip(shape)
            .let { m -> when {
                failed -> m.background(Color(0xFFFFE4E2))
                mine -> m.background(Brush.linearGradient(listOf(Color(0xFF2B8CF0), Nf.Blue)))
                else -> m.background(MaterialTheme.colorScheme.surface)
            } }
            .let { if (onClick != null) it.pressable(onClick) else it }
            .padding(start = if (!mine && tail) 20.dp else 12.dp, end = if (mine && tail) 20.dp else 12.dp, top = 7.dp, bottom = 6.dp)
        Column(base) {
            if (sender != null) Text(sender, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Nf.Blue)
            Text(body, color = when { failed -> Nf.RedText; mine -> Color.White; else -> MaterialTheme.colorScheme.onSurface }, style = MaterialTheme.typography.bodyLarge)
            Text(meta + ticks, color = if (mine && !failed) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
        }
    }
}

private fun shortTime(at: java.time.Instant): String {
    val z = at.atZone(DLA)
    val today = LocalDate.now(DLA)
    return when (z.toLocalDate()) {
        today -> DateTimeFormatter.ofPattern("HH:mm").format(z)
        today.minusDays(1) -> "Hier"
        else -> DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE).format(z)
    }
}
