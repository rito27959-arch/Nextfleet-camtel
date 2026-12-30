package cm.camtel.nextfleet.mobile.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import cm.camtel.nextfleet.mobile.data.Repository
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.data.SessionGuard
import cm.camtel.nextfleet.mobile.data.SessionStore
import cm.camtel.nextfleet.mobile.tracking.Crypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Session gardée entre deux lancements : stockage chiffré, restauration, expiration (401), hors ligne.
 * L'Android Keystore n'existe pas sur la JVM : la boîte de test est un AES-GCM logiciel au même format (IV | texte).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SessionTest {

    private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val box = object : Crypto.Box {
        override fun seal(plain: ByteArray): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key)
            return c.iv + c.doFinal(plain)
        }
        override fun open(sealed: ByteArray): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, 12))
            return c.doFinal(sealed, 12, sealed.size - 12)
        }
    }
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("session-test", Context.MODE_PRIVATE)
    private val store = SessionStore(prefs, box)
    private val session = Session("jeton-opaque-123", "felix.kamga", "Félix Kamga", listOf("DRIVER"), false)

    @Before fun clean() { prefs.edit().clear().commit() }

    @Test
    fun stockageChiffreEtRestauration() {
        store.save(session, "https://nexfleet.example")
        val raw = prefs.all.values.joinToString(" ")
        assertFalse("le jeton ne doit jamais être lisible en clair", raw.contains("jeton-opaque-123"))
        assertFalse(raw.contains("Félix"))
        val back = store.load()!!
        assertEquals("jeton-opaque-123", back.session.token)
        assertEquals("felix.kamga", back.session.login)
        assertEquals(listOf("DRIVER"), back.session.roles)
        assertEquals("https://nexfleet.example", back.apiUrl)
        assertFalse(back.session.demo)
    }

    @Test
    fun aucunMotDePasseStocke() {
        store.save(session, "https://nexfleet.example")
        val plain = String(box.open(android.util.Base64.decode(prefs.getString("session", null), android.util.Base64.NO_WRAP)))
        // exactement ces champs : aucun ne contient de mot de passe (« mustChangePassword » n'est qu'un indicateur booléen)
        val keys = org.json.JSONObject(plain).keys().asSequence().toSet()
        assertEquals(setOf("v", "token", "login", "displayName", "roles", "demo", "mustChangePassword", "apiUrl", "savedAt"), keys)
        assertTrue(org.json.JSONObject(plain).get("mustChangePassword") is Boolean)
    }

    @Test
    fun donneeIllisibleEffacee() {
        prefs.edit().putString("session", "AAAA").commit()
        assertNull(store.load())
        assertNull(prefs.getString("session", null))
    }

    @Test
    fun expirationGardeLIdentifiantDeconnexionEffaceTout() {
        store.save(session, "https://nexfleet.example")
        store.expire()
        assertNull(store.load())
        assertEquals("felix.kamga", store.lastLogin())
        assertTrue(store.consumeExpired())
        assertFalse("le motif n'est montré qu'une fois", store.consumeExpired())
        store.save(session, "https://nexfleet.example")
        store.clearAll()
        assertNull(store.load())
        assertNull(store.lastLogin())
    }

    @Test
    fun revalidation401Expire() {
        val r = SessionGuard.revalidate({ throw Repository.RepositoryException(Repository.RepositoryException.Kind.UNAUTHORIZED, "401") }, session)
        assertEquals(SessionGuard.Outcome.EXPIRED, r.outcome)
        assertNull(r.session)
    }

    @Test
    fun horsLigneOnGardeLaSession() {
        for (k in listOf(Repository.RepositoryException.Kind.NETWORK, Repository.RepositoryException.Kind.SERVER)) {
            val r = SessionGuard.revalidate({ throw Repository.RepositoryException(k, "injoignable") }, session)
            assertEquals(SessionGuard.Outcome.OFFLINE, r.outcome)
            assertSame(session, r.session)
        }
    }

    @Test
    fun revalidationMetAJourLesRoles() {
        val fresh = Session("jeton-opaque-123", "felix.kamga", "Félix Kamga", listOf("DRIVER", "MAINTENANCE"), false)
        val r = SessionGuard.revalidate({ fresh }, session)
        assertEquals(SessionGuard.Outcome.VALID, r.outcome)
        assertEquals(listOf("DRIVER", "MAINTENANCE"), r.session.roles)
    }
}
