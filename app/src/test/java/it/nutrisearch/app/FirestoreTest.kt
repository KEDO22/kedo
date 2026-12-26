package it.nutrisearch.app

import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.Firestore
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.HistoryEntry
import it.nutrisearch.app.data.Timestamp
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifica le richieste REST su un server finto (nessun accesso al database reale). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FirestoreTest {
    private val server = MockWebServer().apply { start() }
    private val db = Firestore("proj", "KEY", server.url("/v1").toString().trimEnd('/'))

    @After fun stop() = server.shutdown()

    @Test fun listsWithPagination() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"documents":[{"name":"projects/proj/databases/(default)/documents/foods/a1","fields":{"name":{"stringValue":"Mela"},"desc":{"stringValue":"52 kcal/100g"}}}],"nextPageToken":"T"}"""))
        server.enqueue(MockResponse().setBody("""{"documents":[{"name":".../foods/b2","fields":{"name":{"stringValue":"Pera"},"kcal":{"integerValue":"57"}}}]}"""))
        val docs = db.list("foods")
        assertEquals(listOf("a1", "b2"), docs.map { it.id })
        val f = Food.fromDoc(docs[1])
        assertEquals(57.0, f.kcal!!, 0.0)
        val r1 = server.takeRequest()
        assertEquals("GET", r1.method)
        assertTrue(r1.path!!, r1.path!!.startsWith("/v1/projects/proj/databases/(default)/documents/foods?key=KEY&pageSize=300"))
        assertTrue(server.takeRequest().path!!.contains("pageToken=T"))
    }

    @Test fun getMissingDocReturnsNull() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        assertNull(db.get("settings/daily"))
    }

    @Test fun patchUsesUpdateMask() = runBlocking {
        server.enqueue(MockResponse().setBody("{}"))
        val d = Daily(diary = "x", waterTotal = 700)
        db.patch("settings/daily", d.toFields(listOf(Daily.K_DIARY, Daily.K_WATER_TOTAL)), listOf(Daily.K_DIARY, Daily.K_WATER_TOTAL))
        val r = server.takeRequest()
        assertEquals("PATCH", r.method)
        assertTrue(r.path!!.endsWith("updateMask.fieldPaths=dailyDiary&updateMask.fieldPaths=waterTotal"))
        val body = JSONObject(r.body.readUtf8()).getJSONObject("fields")
        assertEquals("x", body.getJSONObject("dailyDiary").getString("stringValue"))
        assertEquals("700", body.getJSONObject("waterTotal").getString("integerValue"))
    }

    @Test fun createHistoryWritesTimestamp() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"name":".../history/h9","fields":{}}"""))
        val e = HistoryEntry("", "ven 13 nov", "2026-11-13T20:00:00Z", 2300, "Cena: …")
        val doc = db.create("history", e.toFields())
        assertEquals("h9", doc.id)
        val r = server.takeRequest()
        assertEquals("POST", r.method)
        val f = JSONObject(r.body.readUtf8()).getJSONObject("fields")
        assertEquals("2026-11-13T20:00:00Z", f.getJSONObject("timestamp").getString("timestampValue"))
    }

    @Test fun dailyRoundTrip() {
        val raw = JSONObject("""{"waterTotal":{"integerValue":"700"},"waterGoal":{"doubleValue":2000},"dailyDiary":{"stringValue":"ciao"},
            "waterLog":{"arrayValue":{"values":[{"mapValue":{"fields":{"amount":{"integerValue":"500"},"time":{"stringValue":"11:24"},"id":{"integerValue":"1731493440000"}}}}]}}}""")
        val d = Daily().merge(Firestore.decodeFields(raw))
        assertEquals(700, d.waterTotal); assertEquals(2000, d.waterGoal); assertEquals("ciao", d.diary)
        assertEquals("11:24", d.waterLog.single().time)
        val back = Daily().merge(Firestore.decodeFields(Firestore.encodeFields(d.toFields())))
        assertEquals(d, back)
        // i campi in attesa di invio non vengono sovrascritti dal cloud
        assertEquals("locale", d.copy(diary = "locale").merge(mapOf("dailyDiary" to "remoto"), setOf("dailyDiary")).diary)
    }

    @Test fun foodFieldsKeepDescForWebApp() {
        val f = Food(name = "Mela", kcal = 52.0)
        val fields = f.toFields()
        assertEquals("Valori per 100 g: 52 kcal.", fields["desc"])
        val back = Food.fromDoc(Firestore.decodeDoc(JSONObject().put("name", "x/id1").put("fields", Firestore.encodeFields(fields))))
        assertEquals(f.copy(id = "id1", desc = "Valori per 100 g: 52 kcal."), back)
        assertTrue(Timestamp("t") == Timestamp("t"))
    }
}
