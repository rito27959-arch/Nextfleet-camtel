package cm.camtel.nextfleet.mobile.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

/** Messagerie : conversations (missions, atelier, personnes) puis fil, avec bulles et saisie flottante. */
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
    LaunchedEffect(Unit) {
        while (true) {
            io { it.conversations() }.onSuccess { list = it.toList(); error = null }.onFailure { if (list == null) error = it.readable() }
            delay(10_000)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 120.dp)) {
        item {
            Text("Messages", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.statusBarsPadding().padding(top = 18.dp, bottom = 12.dp, start = 4.dp))
        }
        error?.let { e -> item { Text(e, color = Nf.RedText, modifier = Modifier.padding(8.dp)) } }
        if (list == null && error == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = Nf.Blue) } }
        if (list?.isEmpty() == true) item { Text("Aucune conversation.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
        items(list.orEmpty(), key = { it.id }) { c ->
            NfCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { onOpen(c.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(c.title, c.kind)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(c.lastAt?.let { shortTime(it) } ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.lastBody ?: c.subtitle ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, modifier = Modifier.weight(1f))
                            if (c.unread > 0) {
                                Box(Modifier.padding(start = 8.dp).size(22.dp).clip(CircleShape).background(Nf.primary), contentAlignment = Alignment.Center) {
                                    Text(c.unread.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Avatar(title: String, kind: Chat.Kind?, size: Int = 46) {
    val brush = when (kind) {
        Chat.Kind.MISSION -> Brush.linearGradient(listOf(Color(0xFF2B8CF0), Nf.BlueDeep))
        Chat.Kind.SERVICE, Chat.Kind.VEHICLE -> Brush.linearGradient(listOf(Color(0xFFFFAA5C), Color(0xFFE8692A)))
        else -> Brush.linearGradient(listOf(Color(0xFF8B7CFF), Color(0xFF5B3FD6)))
    }
    val initials = title.split(' ', '·', '-').filter { it.isNotBlank() && it[0].isLetter() }.take(2).joinToString("") { it.take(1) }.uppercase(Locale.FRANCE)
    Box(Modifier.size(size.dp).clip(if (kind == Chat.Kind.DIRECT) CircleShape else RoundedCornerShape((size * 0.3f).dp)).background(brush),
        contentAlignment = Alignment.Center) {
        if (kind == Chat.Kind.MISSION) Emblem((size * 0.58f).dp)
        else Text(initials.ifEmpty { "•" }, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

private class Pending(val clientId: String, val body: String, val failed: Boolean)

@Composable
private fun ThreadView(id: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var lines by remember { mutableStateOf<List<Models.ChatLine>>(emptyList()) }
    var pending by remember { mutableStateOf<List<Pending>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(id, tick) {
        io { r -> r.messages(id).also { runCatching { r.markRead(id) } } }.onSuccess { lines = it.toList() }
        io { r -> r.conversations().firstOrNull { it.id == id }?.title ?: "" }.onSuccess { title = it }
    }
    LaunchedEffect(id) { while (true) { delay(5000); tick++ } }
    DisposableEffect(id) {
        val live = NexFleetApp.get().repository()?.messagesLive { conv -> if (conv == id) tick++ }
        onDispose { runCatching { live?.close() } }
    }
    val count = lines.size + pending.size
    LaunchedEffect(count) { if (count > 0) listState.animateScrollToItem(count - 1) }

    fun send(p: Pending) {
        scope.launch {
            io { it.send(id, p.clientId, p.body) }
                .onSuccess { pending = pending.filterNot { x -> x.clientId == p.clientId }; tick++ }
                .onFailure { pending = pending.map { x -> if (x.clientId == p.clientId) Pending(x.clientId, x.body, true) else x } }
        }
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF7FAFF), Color(0xFFEEF4FC)))).imePadding()) {
        Row(Modifier.fillMaxWidth().shadow(6.dp).background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).pressable(onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Nf.Blue)
            }
            Avatar(title.ifBlank { "?" }, Chat.Kind.MISSION, 38)
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            var prevDay: LocalDate? = null
            lines.forEachIndexed { i, l ->
                val day = l.at.atZone(DLA).toLocalDate()
                if (day != prevDay) {
                    val label = if (day == LocalDate.now(DLA)) "Aujourd'hui" else DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRANCE).format(day)
                    item(key = "d$i") { DayPill(label) }
                    prevDay = day
                }
                val prev = lines.getOrNull(i - 1)
                val first = prev == null || prev.senderName != l.senderName || prev.mine != l.mine
                item(key = "m${l.seq}") { Bubble(l.body, l.mine, if (!l.mine && first) l.senderName else null, HM.format(l.at), if (l.mine) l.state else null, false) }
            }
            items(pending, key = { "p" + it.clientId }) { p ->
                Bubble(p.body, true, null, if (p.failed) "Non envoyé · toucher pour réessayer" else "Envoi…", null, p.failed) {
                    if (p.failed) { pending = pending.map { x -> if (x.clientId == p.clientId) Pending(x.clientId, x.body, false) else x }; send(p) }
                }
            }
        }
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 112.dp, top = 6.dp).fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(30.dp), spotColor = Color(0x550A285A)).clip(RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.surface).padding(start = 4.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextField(text, { text = it }, placeholder = { Text("Message") }, modifier = Modifier.weight(1f), maxLines = 4,
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            val canSend = text.isNotBlank()
            Box(Modifier.size(42.dp).clip(CircleShape).background(if (canSend) Nf.primary else Brush.linearGradient(listOf(Color(0xFFC9D3E2), Color(0xFFC9D3E2))))
                .pressable({
                    val p = Pending(UUID.randomUUID().toString(), text.trim(), false)
                    pending = pending + p; text = ""; send(p)
                }, canSend), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun DayPill(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x0F0A285A)).padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

@Composable
private fun Bubble(body: String, mine: Boolean, sender: String?, meta: String, state: Chat.DeliveryState?, failed: Boolean, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (sender != null) Text(sender, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp, bottom = 3.dp, top = 6.dp))
        val shape = if (mine) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
        val base = Modifier.widthIn(max = 290.dp).shadow(if (mine) 8.dp else 4.dp, shape, spotColor = if (mine) Nf.Blue else Color(0x330A285A)).clip(shape)
            .let { m -> when {
                failed -> m.background(Color(0x1FFF453A))
                mine -> m.background(Brush.linearGradient(listOf(Color(0xFF2079E3), Nf.Blue)))
                else -> m.background(MaterialTheme.colorScheme.surface).border(1.dp, Color(0x0F0A285A), shape)
            } }
            .let { if (onClick != null) it.pressable(onClick) else it }
            .padding(horizontal = 14.dp, vertical = 9.dp)
        Column(base) {
            Text(body, color = when { failed -> Nf.RedText; mine -> Color.White; else -> MaterialTheme.colorScheme.onSurface }, style = MaterialTheme.typography.bodyLarge)
            Text(meta + when (state) { Chat.DeliveryState.LU -> "  ✓✓ Lu"; Chat.DeliveryState.DISTRIBUE -> "  ✓✓"; Chat.DeliveryState.ENVOYE -> "  ✓"; else -> "" },
                color = if (mine && !failed) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))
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
