package cm.camtel.nextfleet.mobile.app

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cm.camtel.nextfleet.mobile.data.Models
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class FuelMode(val title: String, val action: String) {
    ORDER("Bon carburant", "Envoyer pour validation"),
    FILL("Saisir un plein", "Enregistrer le plein"),
}

/**
 * Carburant (Compose) : demande de bon soumise à validation, ou saisie d'un plein avec compteur, plein complet et
 * photo du reçu. Un plein sans bon exige un motif d'exception. Le renvoi après coupure ne crée pas de doublon
 * (clé de requête unique par saisie).
 */
@Composable
fun FuelScreen(mode: FuelMode, preferredRegistration: String?, onClose: (String?) -> Unit) {
    BackHandler { onClose(null) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val requestKey = remember { "android-" + UUID.randomUUID() }
    var vehicles by remember { mutableStateOf<List<Models.VehicleRef>>(emptyList()) }
    var suppliers by remember { mutableStateOf<List<Models.Supplier>>(emptyList()) }
    var orders by remember { mutableStateOf<List<Models.FuelOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var vehicle by remember { mutableStateOf<Models.VehicleRef?>(null) }
    var supplier by remember { mutableStateOf<Models.Supplier?>(null) }
    var order by remember { mutableStateOf<Models.FuelOrder?>(null) }
    var liters by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("7") }
    var reason by remember { mutableStateOf("") }
    var receiptRef by remember { mutableStateOf("") }
    var exception by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(true) }
    var photo by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && i >= 0) c.getString(i) else null
            } ?: "recu.jpg"
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.size <= 10 * 1024 * 1024) photo = name to bytes
            else error = "Photo illisible ou trop lourde (10 Mo maximum)."
        }
    }

    LaunchedEffect(Unit) {
        io { r -> Triple(r.vehicles().toList(), r.suppliers().toList(), if (mode == FuelMode.FILL) r.fuelOrders().toList() else emptyList()) }
            .onSuccess { (v, s, o) ->
                vehicles = v; suppliers = s; orders = o.filter { it.usable() }
                vehicle = v.firstOrNull { it.registration == preferredRegistration } ?: v.firstOrNull()
                supplier = s.firstOrNull()
                error = when {
                    v.isEmpty() -> "Aucun véhicule dans votre périmètre."
                    s.isEmpty() -> "Aucune station enregistrée : le gestionnaire du parc doit d'abord ajouter les stations-service."
                    else -> null
                }
            }.onFailure { error = it.readable() }
        loading = false
    }

    fun num(s: String): Double? = s.replace(" ", "").replace(',', '.').toDoubleOrNull()

    fun submit() {
        val v = vehicle ?: return
        val s = supplier ?: return
        val l = num(liters)
        if (l == null || l <= 0) { error = "Litres : indiquez une quantité."; return }
        busy = true; error = null
        scope.launch {
            val r = if (mode == FuelMode.ORDER) {
                val m = num(amount)
                if (m == null || m <= 0) { busy = false; error = "Montant : indiquez le montant en FCFA."; return@launch }
                val until = LocalDate.now(ZoneId.of("Africa/Douala")).plusDays((num(days) ?: 7.0).toLong().coerceIn(0, 60))
                io { it.requestFuel(v.id, s.id, l, m, until, reason.trim()) }.map { "Bon ${it.orderNumber} envoyé pour validation." }
            } else {
                val p = num(price)
                val o = order
                when {
                    p == null || p <= 0 -> { busy = false; error = "Prix au litre : champ obligatoire."; return@launch }
                    receiptRef.isBlank() -> { busy = false; error = "N° du reçu : champ obligatoire."; return@launch }
                    o == null && exception.trim().length < 5 -> { busy = false; error = "Sans bon, le motif d'exception est obligatoire."; return@launch }
                }
                val ph = photo
                io { r ->
                    val fileId = ph?.let { r.upload("FUEL_RECEIPT", v.id, it.first, it.second) }
                    r.recordFill(requestKey, o?.id, if (o == null) exception.trim() else null, v.id, s.id, Instant.now(), num(km), l, p!!,
                        full, receiptRef.trim(), fileId)
                    "Plein enregistré pour ${v.registration}."
                }
            }
            busy = false
            r.onSuccess { onClose(it) }.onFailure { error = it.readable() }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(mode.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            Box(Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).pressable({ onClose(null) }),
                contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, contentDescription = "Fermer") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Text(if (mode == FuelMode.ORDER) "Le bon est soumis à validation ; une autre personne habilitée le valide avant le plein."
                else "Le compteur et le plein complet permettent de calculer la consommation réelle. Joignez la photo du reçu.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (loading) Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = Nf.Blue) }
            else {
                SectionTitle("Véhicule et station")
                FormCard {
                    Picker("Véhicule", vehicles, vehicle, { it.registration + " · " + it.label }) { vehicle = it }
                    Hair()
                    if (mode == FuelMode.FILL) {
                        Picker("Bon", listOf<Models.FuelOrder?>(null) + orders, order, { it?.toString() ?: "Sans bon (exception)" }) { order = it }
                        Hair()
                    }
                    Picker("Station", suppliers, supplier, { it.name }) { supplier = it }
                }
                SectionTitle(if (mode == FuelMode.ORDER) "Demande" else "Plein")
                FormCard {
                    Input("Litres", liters, KeyboardType.Decimal) { liters = it }
                    Hair()
                    if (mode == FuelMode.ORDER) {
                        Input("Montant (FCFA)", amount, KeyboardType.Number) { amount = it }
                        Hair()
                        Input("Valable (jours)", days, KeyboardType.Number) { days = it }
                        Hair()
                        Input("Motif", reason, KeyboardType.Text) { reason = it }
                    } else {
                        Input("Prix au litre (FCFA)", price, KeyboardType.Decimal) { price = it }
                        Hair()
                        Input("Compteur (km)", km, KeyboardType.Number) { km = it }
                        Hair()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Plein complet", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(full, { full = it }, colors = SwitchDefaults.colors(checkedTrackColor = Nf.Blue))
                        }
                        Hair()
                        Input("N° du reçu", receiptRef, KeyboardType.Text) { receiptRef = it }
                        if (order == null) {
                            Hair()
                            Input("Motif d'exception (sans bon)", exception, KeyboardType.Text) { exception = it }
                        }
                    }
                }
                if (mode == FuelMode.FILL) {
                    Spacer(Modifier.height(12.dp))
                    TintedButton(photo?.let { "Reçu : " + it.first } ?: "Ajouter la photo du reçu", Modifier.fillMaxWidth()) { picker.launch("image/*") }
                }
            }
            error?.let { Text(it, color = Nf.RedText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 14.dp, start = 4.dp)) }
            Spacer(Modifier.height(24.dp))
        }
        PrimaryButton(mode.action, Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding().padding(bottom = 12.dp),
            enabled = !loading && vehicle != null && supplier != null, busy = busy) { submit() }
    }
}

@Composable
private fun FormCard(content: @Composable () -> Unit) {
    NfCard(Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun Hair() = Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Nf.Separator))

@Composable
private fun Input(label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    TextField(value, onChange, singleLine = true, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
}

@Composable
private fun <T> Picker(label: String, items: List<T>, selected: T?, text: (T) -> String, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().pressable({ open = true }).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(if (selected == null && items.isEmpty()) "—" else text(selected ?: items.first()), style = MaterialTheme.typography.bodyMedium,
                color = Nf.Blue, maxLines = 1, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            Text("⌄", color = Nf.Blue)
        }
        DropdownMenu(open, { open = false }) {
            items.forEach { item ->
                DropdownMenuItem(text = { Text(text(item)) }, onClick = { onPick(item); open = false })
            }
        }
    }
}
