package cm.camtel.nextfleet.mobile.app

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.mobile.data.Models
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

enum class FuelMode(val title: String, val action: String) {
    ORDER("Bon carburant", "Envoyer pour validation"),
    FILL("Saisir un plein", "Enregistrer le plein"),
}

/**
 * Carburant : demande de bon soumise à validation (une autre personne habilitée valide), ou saisie d'un plein avec
 * compteur, plein complet et photo du reçu. Un plein sans bon exige un motif d'exception. Le renvoi après coupure ne
 * crée pas de doublon (clé de requête unique par saisie). En tête, le chiffre qui compte, en grand.
 */
@Composable
fun FuelScreen(mode: FuelMode, preferredRegistration: String?, initial: Map<String, String> = emptyMap(), onClose: (String?) -> Unit) {
    BackHandler { onClose(null) }
    val ctx = LocalContext.current
    val c = Nf.colors
    val scope = rememberCoroutineScope()
    val requestKey = remember { "android-" + UUID.randomUUID() }
    var vehicles by remember { mutableStateOf<List<Models.VehicleRef>>(emptyList()) }
    var suppliers by remember { mutableStateOf<List<Models.Supplier>>(emptyList()) }
    var orders by remember { mutableStateOf<List<Models.FuelOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadFailure by remember { mutableStateOf<Throwable?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var vehicle by remember { mutableStateOf<Models.VehicleRef?>(null) }
    var supplier by remember { mutableStateOf<Models.Supplier?>(null) }
    var order by remember { mutableStateOf<Models.FuelOrder?>(null) }
    var liters by remember { mutableStateOf(initial["liters"] ?: "") }
    var amount by remember { mutableStateOf(initial["amount"] ?: "") }
    var price by remember { mutableStateOf(initial["price"] ?: "") }
    var km by remember { mutableStateOf(initial["km"] ?: "") }
    var days by remember { mutableStateOf("7") }
    var reason by remember { mutableStateOf(initial["reason"] ?: "") }
    var receiptRef by remember { mutableStateOf(initial["receipt"] ?: "") }
    var exception by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(true) }
    var photo by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { cur ->
                val i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cur.moveToFirst() && i >= 0) cur.getString(i) else null
            } ?: "recu.jpg"
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.size <= 10 * 1024 * 1024) photo = name to bytes
            else error = "Photo illisible ou trop lourde (10 Mo maximum)."
        }
    }

    LaunchedEffect(attempt) {
        loading = true; loadFailure = null
        io { r -> Triple(r.vehicles().toList(), r.suppliers().toList(), if (mode == FuelMode.FILL) r.fuelOrders().toList() else emptyList()) }
            .onSuccess { (v, s, o) ->
                vehicles = v; suppliers = s; orders = o.filter { it.usable() }
                vehicle = v.firstOrNull { it.registration == preferredRegistration } ?: v.firstOrNull()
                supplier = s.firstOrNull()
                order = orders.firstOrNull { it.registration == vehicle?.registration }
                error = when {
                    v.isEmpty() -> "Aucun véhicule dans votre périmètre."
                    s.isEmpty() -> "Aucune station enregistrée : le gestionnaire du parc doit d'abord ajouter les stations-service."
                    else -> null
                }
            }.onFailure { loadFailure = it }
        loading = false
    }

    fun num(s: String): Double? = s.replace(" ", "").replace(" ", "").replace(',', '.').toDoubleOrNull()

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
                val until = LocalDate.now(DOUALA).plusDays((num(days) ?: 7.0).toLong().coerceIn(0, 60))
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

    val l = num(liters) ?: 0.0
    val total = if (mode == FuelMode.ORDER) num(amount) ?: 0.0 else l * (num(price) ?: 0.0)

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s5, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Text(mode.title, style = Nf.type.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            RoundButton(Icons.Filled.Close, "Fermer") { onClose(null) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.s5)) {
            // le chiffre héros : litres, puis montant en chiffres tabulaires
            MorphTile(if (mode == FuelMode.ORDER) c.expressiveRose else c.expressiveIndigo, Modifier.fillMaxWidth()) {
                val fg = if (mode == FuelMode.ORDER) c.expressiveOnRose else c.expressiveOnIndigo
                Fx(if (mode == FuelMode.ORDER) FxIcons.ticket else FxIcons.fuel, Target.driving, Modifier.align(Alignment.TopEnd).padding(Space.s5))
                Column(Modifier.padding(Space.s6)) {
                    Text(if (mode == FuelMode.ORDER) "Demande · ${vehicle?.registration ?: "—"}" else "Plein · ${vehicle?.registration ?: "—"}",
                        style = Nf.type.label, color = fg)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(if (l > 0) groupFr(Math.round(l)) else "0", style = Nf.type.hero, color = fg)
                        Text(" L", style = Nf.type.titleLarge, color = fg, modifier = Modifier.padding(bottom = Space.s5))
                    }
                    Text(groupFr(Math.round(total)) + " FCFA", style = Nf.type.numeric, color = fg)
                    if (mode == FuelMode.FILL) Text(order?.let { "Bon ${it.orderNumber} · reste ${groupFr(Math.round(it.authorizedLiters - it.deliveredLiters))} L" }
                        ?: "Sans bon : motif d'exception obligatoire", style = Nf.type.caption, color = fg)
                }
            }
            Spacer(Modifier.height(Space.s4))
            Text(if (mode == FuelMode.ORDER) "Le bon est soumis à validation : une autre personne habilitée le valide avant le plein."
                else "Le compteur et le plein complet permettent de calculer la consommation réelle. Joignez la photo du reçu.",
                style = Nf.type.body, color = c.textSecondary)
            val lf = loadFailure
            if (loading) Loading()
            else if (lf != null) EtatIllustre(lf.etat(), vars = mapOf("code" to lf.code(), "role" to ""), onAction = { attempt++ })
            else {
                SectionTitle("Véhicule et station")
                Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    NfPicker("Véhicule", vehicles, vehicle, { it.registration + " · " + it.label }, Modifier.fillMaxWidth()) { vehicle = it }
                    if (mode == FuelMode.FILL) NfPicker("Bon", listOf<Models.FuelOrder?>(null) + orders, order, { it?.toString() ?: "Sans bon (exception)" },
                        Modifier.fillMaxWidth()) { order = it }
                    NfPicker("Station", suppliers, supplier, { it.name }, Modifier.fillMaxWidth()) { supplier = it }
                }
                SectionTitle(if (mode == FuelMode.ORDER) "Demande" else "Plein")
                Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                        NfField(liters, { liters = it }, "Litres", Modifier.weight(1f), placeholder = "40", type = KeyboardType.Decimal)
                        if (mode == FuelMode.ORDER) NfField(amount, { amount = it }, "Montant (FCFA)", Modifier.weight(1f), placeholder = "33 600", type = KeyboardType.Number)
                        else NfField(price, { price = it }, "Prix / litre (FCFA)", Modifier.weight(1f), placeholder = "840", type = KeyboardType.Decimal)
                    }
                    if (mode == FuelMode.ORDER) {
                        NfField(days, { days = it }, "Valable (jours)", Modifier.fillMaxWidth(), type = KeyboardType.Number)
                        NfField(reason, { reason = it }, "Motif", Modifier.fillMaxWidth(), placeholder = "Mission, tournée…")
                    } else {
                        NfField(km, { km = it }, "Compteur (km)", Modifier.fillMaxWidth(), placeholder = "61 204", type = KeyboardType.Number)
                        NfSwitchRow("Plein complet", full, detail = "Nécessaire au calcul de la consommation") { full = it }
                        NfField(receiptRef, { receiptRef = it }, "N° du reçu", Modifier.fillMaxWidth())
                        if (order == null) NfField(exception, { exception = it }, "Motif d'exception (sans bon)", Modifier.fillMaxWidth())
                        PillButton(photo?.let { "Reçu : " + it.first } ?: "Ajouter la photo du reçu", Modifier.fillMaxWidth(), kind = PillKind.QUIET,
                            icon = if (photo == null) Icons.Filled.Add else null) { picker.launch("image/*") }
                    }
                }
            }
            error?.let { Spacer(Modifier.height(Space.s4)); NoticeCard(Statut.ALERTE, it) }
            Spacer(Modifier.height(Space.s6))
        }
        PillButton(mode.action, Modifier.fillMaxWidth().padding(horizontal = Space.s5).navigationBarsPadding().padding(bottom = Space.s3),
            kind = PillKind.ACTION, height = Target.field, enabled = !loading && vehicle != null && supplier != null, busy = busy, trailingArrow = true) { submit() }
    }
}
