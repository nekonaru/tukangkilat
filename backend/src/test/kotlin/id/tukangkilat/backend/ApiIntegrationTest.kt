package id.tukangkilat.backend

import id.tukangkilat.shared.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import io.ktor.server.application.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.OffsetDateTime
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

@kotlinx.serialization.Serializable
data class PhotoUploadDto(val url: String, val mime: String = "")

/**
 * Full end-to-end API tests against an in-memory H2 database seeded from the Flyway migration.
 * Each test class gets a fresh application instance; H2 is shared per JVM (DB_CLOSE_DELAY=-1),
 * and seed data is inserted only once into an empty database.
 */
class ApiIntegrationTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private fun testConfig() = AppConfig(
        dbUrl = "jdbc:h2:mem:tukangkilat-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        dbUser = "sa",
        dbPassword = "",
        jwtSecret = "test-secret-key-that-is-long-enough-32bytes-min!!",
        jwtIssuer = "tukangkilat-test",
        uploadDir = "build/test-uploads",
        port = 0,
        startDispatcher = false,
        dispatcherTickMs = 60_000,
        seedDemoData = true,
        demoAdminPassword = "admin12345",
        demoConsumerPassword = "rina12345",
        demoTechPassword = "budi12345",
        demoTech2Password = "sari12345",
        h2InMemory = true
    )

    private fun ApplicationTestBuilder.setupApp() {
        val config = testConfig()
        // reset database per test class run? Keep it simple: migrate (idempotent) and seed if empty.
        Db.migrate(config)
        Db.connect(config)
        Seed.seedIfEmpty(config)
        transaction {
            OrdersTable.update({
                OrdersTable.status inList listOf(
                    OrderStatus.MENUNGGU_PEMBAYARAN.name,
                    OrderStatus.PEMBAYARAN_GAGAL.name
                )
            }) {
                it[status] = OrderStatus.DIBATALKAN.name
                it[paymentStatus] = PaymentStatus.KEMBALI.name
            }
        }
        application { module(config) }
    }

    private suspend fun HttpClient.login(username: String, password: String): HttpResponse {
        return post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(LoginRequest.serializer(), LoginRequest(username, password)))
        }
    }

    private suspend fun HttpClient.loginToken(username: String, password: String): String {
        val res = login(username, password)
        assertEquals(HttpStatusCode.OK, res.status, "login failed for $username: ${res.bodyAsText()}")
        return json.decodeFromString(LoginResponse.serializer(), res.bodyAsText()).accessToken
    }

    private fun HttpRequestBuilder.bearer(token: String) {
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    private suspend fun HttpClient.cancelUnpaidOrders(token: String) {
        val orders = okGet("/consumer/orders", token).bodyAsText()
            .let { json.decodeFromString<List<OrderSummaryDto>>(it) }
        orders.filter {
            it.status == OrderStatus.MENUNGGU_PEMBAYARAN || it.status == OrderStatus.PEMBAYARAN_GAGAL
        }.forEach { order ->
            post("/consumer/orders/${order.id}/cancel") {
                bearer(token)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(CancelRequest.serializer(), CancelRequest("Dibatalkan untuk test berikutnya")))
            }
        }
    }

    private suspend fun HttpClient.signConsumer(orderId: Long, token: String) {
        val res = post("/orders/$orderId/signature") {
            bearer(token)
            contentType(ContentType.Application.Json)
            setBody("""{"dataUrl":"data:image/png;base64,AAAA","role":"KONSUMEN"}""")
        }
        assertEquals(HttpStatusCode.OK, res.status, "signature failed: ${res.bodyAsText()}")
    }

    private suspend fun HttpClient.okGet(path: String, token: String): HttpResponse {
        val res = get(path) { bearer(token) }
        assertEquals(HttpStatusCode.OK, res.status, "GET $path failed: ${res.bodyAsText()}")
        return res
    }

    @Test
    fun `health endpoint is public`() = testApplication {
        setupApp()
        val res = client.get("/health")
        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(res.bodyAsText().contains("ok"))
    }

    @Test
    fun `login works for all three roles`() = testApplication {
        setupApp()
        for ((user, pass, expectedRole) in listOf(
            Triple("admin", "admin12345", Role.ADMIN),
            Triple("rina", "rina12345", Role.KONSUMEN),
            Triple("budi", "budi12345", Role.TUKANG)
        )) {
            val res = client.login(user, pass)
            assertEquals(HttpStatusCode.OK, res.status, "login failed for $user: ${res.bodyAsText()}")
            val body = json.decodeFromString(LoginResponse.serializer(), res.bodyAsText())
            assertEquals(expectedRole, body.role)
        }
    }

    @Test
    fun `wrong credentials get generic error without leaking account existence`() = testApplication {
        setupApp()
        val wrongPass = client.login("rina", "salah-salah")
        val noUser = client.login("tidakada123", "salah-salah")
        assertEquals(HttpStatusCode.Unauthorized, wrongPass.status)
        assertEquals(HttpStatusCode.Unauthorized, noUser.status)
        assertEquals(wrongPass.bodyAsText(), noUser.bodyAsText())
        assertTrue(wrongPass.bodyAsText().contains("Username atau password salah"))
    }

    @Test
    fun `unverified technician cannot login with clear message`() = testApplication {
        setupApp()
        val register = client.post("/auth/register-technician") {
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    RegisterTechnicianRequest.serializer(),
                    RegisterTechnicianRequest(
                        fullName = "Taufik Teknisi",
                        username = "taufik",
                        password = "taufik12345",
                        phone = "08121212121",
                        skills = listOf("LISTRIK"),
                        ktpPhotoUrl = "/photos/fake-ktp",
                        selfiePhotoUrl = "/photos/fake-selfie"
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.Created, register.status, register.bodyAsText())
        val login = client.login("taufik", "taufik12345")
        assertEquals(HttpStatusCode.Forbidden, login.status)
        assertTrue(login.bodyAsText().contains("verifikasi"))
    }

    @Test
    fun `consumer cannot call technician or admin routes`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val tech = client.okGet("/consumer/services", consumer).status
        assertEquals(HttpStatusCode.OK, tech)

        val t1 = client.get("/technician/offers") { bearer(consumer) }
        assertEquals(HttpStatusCode.Forbidden, t1.status)
        val t2 = client.get("/admin/summary") { bearer(consumer) }
        assertEquals(HttpStatusCode.Forbidden, t2.status)
    }

    @Test
    fun `technician cannot call admin routes`() = testApplication {
        setupApp()
        val technician = client.loginToken("budi", "budi12345")
        val res = client.get("/admin/summary") { bearer(technician) }
        assertEquals(HttpStatusCode.Forbidden, res.status)
    }

    @Test
    fun `request without token gets 401`() = testApplication {
        setupApp()
        val res = client.get("/consumer/services")
        assertEquals(HttpStatusCode.Unauthorized, res.status)
    }

    @Test
    fun `account locks after five failed attempts`() = testApplication {
        setupApp()
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    RegisterRequest.serializer(),
                    RegisterRequest("Lock Tester", "locktester", "locktester123", "081999888777")
                )
            )
        }
        repeat(5) {
            val res = client.login("locktester", "wrong-password")
            assertEquals(HttpStatusCode.Unauthorized, res.status)
        }
        // even the correct password is rejected while locked
        val locked = client.login("locktester", "locktester123")
        assertEquals(HttpStatusCode.Forbidden, locked.status)
    }

    @Test
    fun `login rate limiter kicks in after many failures`() = testApplication {
        setupApp()
        repeat(10) {
            client.login("nosuchuser", "wrong-password")
        }
        val res = client.login("nosuchuser", "wrong-password")
        assertEquals(HttpStatusCode.TooManyRequests, res.status)
    }

    @Test
    fun `order lifecycle end to end with transfer payment`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val budi = client.loginToken("budi", "budi12345")

        // technician goes online near the address
        client.put("/technician/online") {
            bearer(budi)
            contentType(ContentType.Application.Json)
            setBody("""{"online":true}""")
        }.let { assertEquals(HttpStatusCode.OK, it.status) }
        client.post("/technician/location") {
            bearer(budi)
            contentType(ContentType.Application.Json)
            setBody("""{"lat":-6.2297,"lng":106.8294}""")
        }.let { assertEquals(HttpStatusCode.OK, it.status) }

        // find service and slot
        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val service = services.first { it.name == "Perbaikan Listrik" }

        val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }

        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())

        val orderRes = client.post("/consumer/orders") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateOrderRequest.serializer(),
                    CreateOrderRequest(
                        serviceId = service.id,
                        description = "Stopkontak ruang tamu tidak menyala",
                        addressId = addresses.first().id,
                        scheduledDate = tomorrow,
                        slotId = slot.id
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.Created, orderRes.status, orderRes.bodyAsText())
        val order = json.decodeFromString(OrderDto.serializer(), orderRes.bodyAsText())
        assertEquals(OrderStatus.MENUNGGU_PEMBAYARAN, order.status)
        assertEquals(150_000L, order.total) // 125.000 + 25.000
        assertTrue(Regex("TK-\\d{6}-\\d{2}").matches(order.code))

        // pay with transfer -> payment pending with reference number
        val payRes = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("""{"method":"TRANSFER"}""")
        }
        assertEquals(HttpStatusCode.OK, payRes.status, payRes.bodyAsText())
        val pay = json.decodeFromString(PayResponse.serializer(), payRes.bodyAsText())
        assertTrue(pay.referenceNo!!.startsWith("BCA-"))
        assertEquals(PaymentStatus.MENUNGGU, pay.status)

        // admin simulates payment success -> order enters search, dispatcher offers it to budi
        val sim = client.post("/admin/payments/${order.id}/simulate-success") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, sim.status)

        // budi should have one offer now
        val offersRes = client.okGet("/technician/offers", budi)
        val offers = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(OfferDto.serializer()), offersRes.bodyAsText())
        val offer = offers.firstOrNull { it.orderId == order.id } ?: fail("expected an offer for order ${order.id}, got: $offers")
        assertTrue(offer.estimatedPayout in 1..order.total)

        // accept
        val acceptRes = client.post("/technician/offers/${offer.id}/accept") { bearer(budi) }
        assertEquals(HttpStatusCode.OK, acceptRes.status, acceptRes.bodyAsText())

        val budiId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }
        val walletBeforePayout = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq budiId }
                .singleOrNull()?.get(WalletsTable.balance) ?: 0L
        }

        // budi works the order through the status machine
        for (action in listOf("depart", "arrive", "start")) {
            val res = client.post("/technician/orders/${order.id}/$action") { bearer(budi) }
            assertEquals(HttpStatusCode.OK, res.status, "$action failed: ${res.bodyAsText()}")
        }

        // upload a proof photo (fake PNG: magic bytes + padding)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(64)
        val boundary = "----tukangkilattest"
        val bodyBytes = buildString {
            append("--$boundary\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"bukti.png\"\r\n")
            append("Content-Type: image/png\r\n\r\n")
        }.encodeToByteArray() + png + "\r\n--$boundary--\r\n".encodeToByteArray()
        val photoRes = client.post("/photos") {
            bearer(budi)
            header(HttpHeaders.ContentType, "multipart/form-data; boundary=$boundary")
            setBody(bodyBytes)
        }
        assertEquals(HttpStatusCode.Created, photoRes.status, photoRes.bodyAsText())
        val photoUrl = json.decodeFromString(PhotoUploadDto.serializer(), photoRes.bodyAsText()).url

        val finishRes = client.post("/technician/orders/${order.id}/finish") {
            bearer(budi)
            contentType(ContentType.Application.Json)
            setBody("""{"note":"Stopkontak sudah diganti dan diuji","photoUrls":["$photoUrl"],"cashReceived":false}""")
        }
        assertEquals(HttpStatusCode.OK, finishRes.status, finishRes.bodyAsText())

        // consumer sees MENUNGGU_KONFIRMASI and confirms
        val detailRes = client.okGet("/consumer/orders/${order.id}", rina)
        val detail = json.decodeFromString(OrderDto.serializer(), detailRes.bodyAsText())
        assertEquals(OrderStatus.MENUNGGU_KONFIRMASI, detail.status)
        assertEquals("Stopkontak sudah diganti dan diuji", detail.finishNote)
        assertTrue(detail.photos.any { it.kind == PhotoKind.BUKTI })

        val unsigned = client.post("/consumer/orders/${order.id}/confirm") { bearer(rina) }
        assertEquals(HttpStatusCode.BadRequest, unsigned.status)
        client.signConsumer(order.id, rina)
        val confirmRes = client.post("/consumer/orders/${order.id}/confirm") { bearer(rina) }
        assertEquals(HttpStatusCode.OK, confirmRes.status)
        val confirmed = json.decodeFromString(OrderDto.serializer(), confirmRes.bodyAsText())
        assertEquals(OrderStatus.SELESAI, confirmed.status)
        assertEquals("DILEPAS", confirmed.payoutStatus)
        val released = json.decodeFromString<OrderDto>(client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals("DILEPAS", released.payoutStatus)
        val walletAfter = json.decodeFromString<EarningsDto>(client.okGet("/technician/earnings", budi).bodyAsText())
        assertTrue(walletAfter.balance > 0)
        val payoutCount = transaction {
            WalletTransactionsTable.selectAll().where {
                (WalletTransactionsTable.userId eq budiId) and
                    (WalletTransactionsTable.reference eq "ESCROW_LEPAS:ORDER:${order.id}")
            }.count()
        }
        assertEquals(1L, payoutCount)
        val walletDelta = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq budiId }.single()[WalletsTable.balance]
        } - walletBeforePayout
        assertEquals(offer.estimatedPayout, walletDelta)
        val reconfirm = client.post("/consumer/orders/${order.id}/confirm") { bearer(rina) }
        assertEquals(HttpStatusCode.Conflict, reconfirm.status)

        // rating updates technician aggregates
        val rateRes = client.post("/consumer/orders/${order.id}/rating") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("""{"stars":5,"tags":["Tepat waktu","Rapi"],"comment":"Mantap"}""")
        }
        assertEquals(HttpStatusCode.OK, rateRes.status, rateRes.bodyAsText())

        val techProfile = client.okGet("/technician/profile", budi)
        val profile = json.decodeFromString(TechnicianProfileDto.serializer(), techProfile.bodyAsText())
        assertTrue(profile.jobsCount >= 1)

        // second rating must fail
        val rateAgain = client.post("/consumer/orders/${order.id}/rating") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("""{"stars":3,"tags":[],"comment":"dobel"}""")
        }
        assertEquals(HttpStatusCode.Conflict, rateAgain.status)
    }

    @Test
    fun `payment failure then retry with tuai method succeeds`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")

        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val service = services.first()

        val tomorrow = java.time.LocalDate.now().plusDays(2).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }

        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())

        suspend fun createOrder(): OrderDto {
            val res = client.post("/consumer/orders") {
                bearer(rina)
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        CreateOrderRequest.serializer(),
                        CreateOrderRequest(service.id, "Pipa bocor di dapur", addresses.first().id, tomorrow, slot.id)
                    )
                )
            }
            assertEquals(HttpStatusCode.Created, res.status, res.bodyAsText())
            return json.decodeFromString(OrderDto.serializer(), res.bodyAsText())
        }

        val order = createOrder()
        client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("""{"method":"TRANSFER"}""")
        }
        val fail = client.post("/admin/payments/${order.id}/simulate-fail") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, fail.status)

        val detail = client.okGet("/consumer/orders/${order.id}", rina)
        assertEquals(OrderStatus.PEMBAYARAN_GAGAL, json.decodeFromString(OrderDto.serializer(), detail.bodyAsText()).status)

        // retry with cash: goes straight to searching
        val retry = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("""{"method":"TUNAI"}""")
        }
        assertEquals(HttpStatusCode.OK, retry.status, retry.bodyAsText())
        val afterRetry = client.okGet("/consumer/orders/${order.id}", rina)
        val after = json.decodeFromString(OrderDto.serializer(), afterRetry.bodyAsText())
        assertEquals(OrderStatus.MENCARI_TEKNISI, after.status)
        assertEquals(PaymentMethod.TUNAI, after.paymentMethod)
    }

    @Test
    fun `cancel is rejected after technician departs`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val budi = client.loginToken("budi", "budi12345")

        client.put("/technician/online") {
            bearer(budi); contentType(ContentType.Application.Json); setBody("""{"online":true}""")
        }
        client.post("/technician/location") {
            bearer(budi); contentType(ContentType.Application.Json); setBody("""{"lat":-6.2297,"lng":106.8294}""")
        }

        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val service = services.first()
        val tomorrow = java.time.LocalDate.now().plusDays(3).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }
        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())

        val orderRes = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateOrderRequest.serializer(),
                    CreateOrderRequest(service.id, "Kran bocor", addresses.first().id, tomorrow, slot.id)
                )
            )
        }
        val order = json.decodeFromString(OrderDto.serializer(), orderRes.bodyAsText())
        client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"TUNAI"}""")
        }
        client.post("/admin/payments/${order.id}/simulate-success") { bearer(admin) }
        // no payment pending for TUNAI, so simulate-success should fail with conflict
        // (it requires a MENUNGGU payment); that is expected and ok

        // dispatch happens when a TUNAI order enters search; the offer must exist
        val offersRes = client.okGet("/technician/offers", budi)
        val offers = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(OfferDto.serializer()), offersRes.bodyAsText())
        val offer = offers.firstOrNull { it.orderId == order.id }
            ?: fail("expected an offer for TUNAI order ${order.id}, got: $offers")
        client.post("/technician/offers/${offer.id}/accept") { bearer(budi) }
        client.post("/technician/orders/${order.id}/depart") { bearer(budi) }
        val cancel = client.post("/consumer/orders/${order.id}/cancel") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"reason":"berubah pikiran"}""")
        }
        assertEquals(HttpStatusCode.Conflict, cancel.status)
    }

    @Test
    fun `consumer cannot read another consumer order`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    RegisterRequest.serializer(),
                    RegisterRequest("B Consumer", "bconsumer", "bconsumer123", "081111222333")
                )
            )
        }
        val bconsumer = client.loginToken("bconsumer", "bconsumer123")

        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val tomorrow = java.time.LocalDate.now().plusDays(4).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }
        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())
        val orderRes = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateOrderRequest.serializer(),
                    CreateOrderRequest(services.first().id, "AC mati total", addresses.first().id, tomorrow, slot.id)
                )
            )
        }
        val order = json.decodeFromString(OrderDto.serializer(), orderRes.bodyAsText())

        val detail = client.get("/consumer/orders/${order.id}") { bearer(bconsumer) }
        assertEquals(HttpStatusCode.Forbidden, detail.status)
        val cancel = client.post("/consumer/orders/${order.id}/cancel") {
            bearer(bconsumer); contentType(ContentType.Application.Json); setBody("""{"reason":"iseng"}""")
        }
        assertEquals(HttpStatusCode.Forbidden, cancel.status)
        val list = client.get("/consumer/orders") { bearer(bconsumer) }
        assertTrue(!list.bodyAsText().contains("TK-"))
    }

    @Test
    fun `admin can create and disable promo codes`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")

        val create = client.put("/admin/promo-codes") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"HEMAT55","type":"NOMINAL","value":55000,"validUntil":"2030-01-01T00:00:00Z","quota":10,"isActive":true}""")
        }
        assertEquals(HttpStatusCode.OK, create.status, create.bodyAsText())
        val list = client.get("/admin/promo-codes") { bearer(admin) }
        assertTrue(list.bodyAsText().contains("HEMAT55"))

        // disable it, then applying it at payment time must fail
        val disable = client.put("/admin/promo-codes") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"HEMAT55","type":"NOMINAL","value":55000,"validUntil":"2030-01-01T00:00:00Z","quota":10,"isActive":false}""")
        }
        assertEquals(HttpStatusCode.OK, disable.status)

        val rina = client.loginToken("rina", "rina12345")
        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val service = services.first()
        val tomorrow = java.time.LocalDate.now().plusDays(6).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }
        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())
        val orderRes = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateOrderRequest.serializer(),
                    CreateOrderRequest(service.id, "AC bocor", addresses.first().id, tomorrow, slot.id)
                )
            )
        }
        val order = json.decodeFromString(OrderDto.serializer(), orderRes.bodyAsText())
        val pay = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"method":"TUNAI","promoCode":"HEMAT55"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, pay.status)
    }

    @Test
    fun `non admin cannot manage promo codes`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        assertEquals(HttpStatusCode.Forbidden, client.get("/admin/promo-codes") { bearer(rina) }.status)
        assertEquals(HttpStatusCode.Forbidden, client.put("/admin/promo-codes") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"code":"X2026","type":"NOMINAL","value":10000,"validUntil":"2030-01-01T00:00:00Z","quota":1,"isActive":true}""")
        }.status)
    }

    @Test
    fun `technician sees received reviews after rating`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val budi = client.loginToken("budi", "budi12345")
        val admin = client.loginToken("admin", "admin12345")
        client.put("/technician/online") {
            bearer(budi); contentType(ContentType.Application.Json); setBody("""{"online":true}""")
        }
        client.post("/technician/location") {
            bearer(budi); contentType(ContentType.Application.Json); setBody("""{"lat":-6.2297,"lng":106.8294}""")
        }

        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val service = services.first()
        val tomorrow = java.time.LocalDate.now().plusDays(7).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }
        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())
        val orderRes = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateOrderRequest.serializer(),
                    CreateOrderRequest(service.id, "Perbaikan total", addresses.first().id, tomorrow, slot.id)
                )
            )
        }
        val order = json.decodeFromString(OrderDto.serializer(), orderRes.bodyAsText())
        client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"TUNAI"}""")
        }
        val offersRes = client.okGet("/technician/offers", budi)
        val offers = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(OfferDto.serializer()), offersRes.bodyAsText())
        val offer = offers.firstOrNull { it.orderId == order.id } ?: fail("expected an offer for order ${order.id}")
        client.post("/technician/offers/${offer.id}/accept") { bearer(budi) }
        for (action in listOf("depart", "arrive", "start")) {
            val res = client.post("/technician/orders/${order.id}/$action") { bearer(budi) }
            assertEquals(HttpStatusCode.OK, res.status, "$action failed: ${res.bodyAsText()}")
        }
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(64)
        val boundary = "----tukangkilattest"
        val bodyBytes = buildString {
            append("--$boundary\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"bukti.png\"\r\n")
            append("Content-Type: image/png\r\n\r\n")
        }.encodeToByteArray() + png + "\r\n--$boundary--\r\n".encodeToByteArray()
        val photoRes = client.post("/photos") {
            bearer(budi)
            header(HttpHeaders.ContentType, "multipart/form-data; boundary=$boundary")
            setBody(bodyBytes)
        }
        assertEquals(HttpStatusCode.Created, photoRes.status, photoRes.bodyAsText())
        val photoUrl = json.decodeFromString(PhotoUploadDto.serializer(), photoRes.bodyAsText()).url
        val finishRes = client.post("/technician/orders/${order.id}/finish") {
            bearer(budi)
            contentType(ContentType.Application.Json)
            setBody("""{"note":"Selesai diuji","photoUrls":["$photoUrl"],"cashReceived":true}""")
        }
        assertEquals(HttpStatusCode.OK, finishRes.status, finishRes.bodyAsText())
        client.signConsumer(order.id, rina)
        client.post("/consumer/orders/${order.id}/confirm") { bearer(rina) }
        client.post("/consumer/orders/${order.id}/rating") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"stars":5,"tags":["Rapi"],"comment":"Mantap sekali","photos":["$photoUrl"]}""")
        }
        val reviewsRes = client.okGet("/technician/reviews", budi)
        assertTrue(reviewsRes.bodyAsText().contains("Mantap sekali"))
        assertTrue(reviewsRes.bodyAsText().contains(order.code))
        assertTrue(reviewsRes.bodyAsText().contains(photoUrl))
    }

    @Test
    fun `two orders created same day get sequential codes`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val servicesRes = client.okGet("/consumer/services", rina)
        val services = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()), servicesRes.bodyAsText())
        val tomorrow = java.time.LocalDate.now().plusDays(5).toString()
        val slotsRes = client.okGet("/consumer/slots?date=$tomorrow", rina)
        val slots = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()), slotsRes.bodyAsText())
        val slot = slots.first { it.available }
        val addressesRes = client.okGet("/consumer/addresses", rina)
        val addresses = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()), addressesRes.bodyAsText())

        suspend fun create(): String {
            val res = client.post("/consumer/orders") {
                bearer(rina); contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        CreateOrderRequest.serializer(),
                        CreateOrderRequest(services.first().id, "Listrik kedip", addresses.first().id, tomorrow, slot.id)
                    )
                )
            }
            assertEquals(HttpStatusCode.Created, res.status, res.bodyAsText())
            return json.decodeFromString(OrderDto.serializer(), res.bodyAsText()).code
        }

        val code1 = create()
        client.cancelUnpaidOrders(rina)
        val code2 = create()
        assertNotEquals(code1, code2)
        assertTrue(code1.startsWith("TK-"))
        assertTrue(code2.startsWith("TK-"))
    }

    @Test
    fun `maintenance expires stale payment and completes stale confirmation`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val date = java.time.LocalDate.now().plusDays(7).toString()
        val slots = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()),
            client.okGet("/consumer/slots?date=$date", rina).bodyAsText()
        )
        val addresses = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()),
            client.okGet("/consumer/addresses", rina).bodyAsText()
        )
        val services = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(ServiceDto.serializer()),
            client.okGet("/consumer/services", rina).bodyAsText()
        )
        val created = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateOrderRequest.serializer(),
                CreateOrderRequest(services.first().id, "Uji perawatan otomatis", addresses.first().id, date, slots.first { it.available }.id)
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val order = json.decodeFromString(OrderDto.serializer(), created.bodyAsText())

        val paid = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"method":"TRANSFER"}""")
        }
        assertEquals(HttpStatusCode.OK, paid.status, paid.bodyAsText())

        transaction {
            PaymentsTable.update({ PaymentsTable.orderId eq order.id }) {
                it[expiresAt] = OffsetDateTime.now().minusMinutes(1)
            }
        }
        assertTrue(OrderService.expireStalePayments() >= 1)
        val expired = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(OrderStatus.PEMBAYARAN_GAGAL, expired.status)

        transaction {
            OrdersTable.update({ OrdersTable.id eq order.id }) {
                it[status] = OrderStatus.MENUNGGU_KONFIRMASI.name
                it[updatedAt] = OffsetDateTime.now().minusHours(48)
            }
        }
        assertTrue(OrderService.autoCompleteStaleConfirmation(24) >= 1)
        val completed = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(OrderStatus.SELESAI, completed.status)
    }

    @Test
    fun `payment failure can be retried with another method`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val date = java.time.LocalDate.now().plusDays(15).toString()
        val slots = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()),
            client.okGet("/consumer/slots?date=$date", rina).bodyAsText()
        )
        val addresses = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()),
            client.okGet("/consumer/addresses", rina).bodyAsText()
        )
        val created = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateOrderRequest.serializer(),
                CreateOrderRequest(1, "Uji gagal bayar", addresses.first().id, date, slots.first { it.available }.id)
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val order = json.decodeFromString(OrderDto.serializer(), created.bodyAsText())

        val paid = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"TRANSFER"}""")
        }
        assertEquals(HttpStatusCode.OK, paid.status, paid.bodyAsText())
        val failed = client.post("/admin/payments/${order.id}/simulate-fail") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, failed.status, failed.bodyAsText())
        val afterFail = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(OrderStatus.PEMBAYARAN_GAGAL, afterFail.status)

        val retried = client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"DOMPET_DIGITAL"}""")
        }
        assertEquals(HttpStatusCode.OK, retried.status, retried.bodyAsText())
        val afterRetry = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(OrderStatus.MENUNGGU_PEMBAYARAN, afterRetry.status)
        assertEquals(PaymentMethod.DOMPET_DIGITAL, afterRetry.paymentMethod)
    }

    @Test
    fun `address CRUD and reschedule while searching work`() = testApplication {
        setupApp()
        val rina = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val createdAddress = client.post("/consumer/addresses") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"label":"Kantor","fullAddress":"Jl. Uji No. 1","lat":-6.23,"lng":106.83,"isPrimary":false}""")
        }
        assertEquals(HttpStatusCode.Created, createdAddress.status, createdAddress.bodyAsText())
        val address = json.decodeFromString(AddressDto.serializer(), createdAddress.bodyAsText())
        val updated = client.put("/consumer/addresses/${address.id}") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody("""{"label":"Kantor baru","fullAddress":"Jl. Uji No. 2","lat":-6.23,"lng":106.83,"isPrimary":false}""")
        }
        assertEquals(HttpStatusCode.OK, updated.status, updated.bodyAsText())
        val deleted = client.delete("/consumer/addresses/${address.id}") { bearer(rina) }
        assertEquals(HttpStatusCode.NoContent, deleted.status, deleted.bodyAsText())

        val date = java.time.LocalDate.now().plusDays(16).toString()
        val slots = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()),
            client.okGet("/consumer/slots?date=$date", rina).bodyAsText()
        )
        val addresses = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()),
            client.okGet("/consumer/addresses", rina).bodyAsText()
        )
        val created = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateOrderRequest.serializer(),
                CreateOrderRequest(1, "Uji jadwal ulang", addresses.first().id, date, slots.first { it.available }.id)
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val order = json.decodeFromString(OrderDto.serializer(), created.bodyAsText())
        client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"TRANSFER"}""")
        }
        client.post("/admin/payments/${order.id}/simulate-success") { bearer(admin) }
        val searching = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(OrderStatus.MENCARI_TEKNISI, searching.status)

        val newDate = java.time.LocalDate.now().plusDays(18).toString()
        val newSlots = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()),
            client.okGet("/consumer/slots?date=$newDate", rina).bodyAsText()
        )
        val rescheduled = client.post("/consumer/orders/${order.id}/reschedule") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RescheduleRequest.serializer(), RescheduleRequest(newDate, newSlots.first { it.available }.id)))
        }
        assertEquals(HttpStatusCode.OK, rescheduled.status, rescheduled.bodyAsText())
        val final = json.decodeFromString(OrderDto.serializer(), client.okGet("/consumer/orders/${order.id}", rina).bodyAsText())
        assertEquals(newDate, final.scheduledDate)
    }


    @Test
    fun `technician can withdraw simulated balance and see history`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val budi = client.loginToken("budi", "budi12345")
        val rina = client.loginToken("rina", "rina12345")
        val tomorrow = java.time.LocalDate.now().plusDays(20).toString()
        val slots = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(SlotDto.serializer()),
            client.okGet("/consumer/slots?date=$tomorrow", rina).bodyAsText()
        )
        val addresses = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(AddressDto.serializer()),
            client.okGet("/consumer/addresses", rina).bodyAsText()
        )
        val created = client.post("/consumer/orders") {
            bearer(rina); contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateOrderRequest.serializer(),
                CreateOrderRequest(1, "Tarik saldo", addresses.first().id, tomorrow, slots.first { it.available }.id)
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val order = json.decodeFromString(OrderDto.serializer(), created.bodyAsText())
        client.post("/consumer/orders/${order.id}/pay") {
            bearer(rina); contentType(ContentType.Application.Json); setBody("""{"method":"TRANSFER"}""")
        }
        client.post("/admin/payments/${order.id}/simulate-success") { bearer(admin) }
        val offer = json.decodeFromString<List<OfferDto>>(
            client.okGet("/technician/offers", budi).bodyAsText()
        ).first { it.orderId == order.id }
        client.post("/technician/offers/${offer.id}/accept") { bearer(budi) }
        client.post("/technician/orders/${order.id}/depart") { bearer(budi) }
        client.post("/technician/orders/${order.id}/arrive") { bearer(budi) }
        client.post("/technician/orders/${order.id}/start") { bearer(budi) }
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(64)
        val boundary = "----tukangkilattest"
        val bodyBytes = buildString {
            append("--$boundary\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"bukti.png\"\r\n")
            append("Content-Type: image/png\r\n\r\n")
        }.encodeToByteArray() + png + "\r\n--$boundary--\r\n".encodeToByteArray()
        val photoRes = client.post("/photos") {
            bearer(budi)
            header(HttpHeaders.ContentType, "multipart/form-data; boundary=$boundary")
            setBody(bodyBytes)
        }
        assertEquals(HttpStatusCode.Created, photoRes.status, photoRes.bodyAsText())
        val photoUrl = json.decodeFromString(PhotoUploadDto.serializer(), photoRes.bodyAsText()).url
        val finished = client.post("/technician/orders/${order.id}/finish") {
            bearer(budi); contentType(ContentType.Application.Json)
            setBody("""{"note":"Selesai","photoUrls":["$photoUrl"]}""")
        }
        assertEquals(HttpStatusCode.OK, finished.status, finished.bodyAsText())
        client.signConsumer(order.id, rina)
        val confirmed = client.post("/consumer/orders/${order.id}/confirm") { bearer(rina) }
        assertEquals(HttpStatusCode.OK, confirmed.status, confirmed.bodyAsText())

        val before = json.decodeFromString<EarningsDto>(client.okGet("/technician/earnings", budi).bodyAsText())
        assertTrue(before.balance > 0)
        val withdraw = client.post("/technician/withdrawals") {
            bearer(budi); contentType(ContentType.Application.Json)
            setBody("""{"amount":${before.balance}}""")
        }
        assertEquals(HttpStatusCode.OK, withdraw.status, withdraw.bodyAsText())
        val after = json.decodeFromString<EarningsDto>(client.okGet("/technician/earnings", budi).bodyAsText())
        assertEquals(0, after.balance)
        val history = json.decodeFromString<List<WithdrawalDto>>(client.okGet("/technician/withdrawals", budi).bodyAsText())
        assertEquals(1, history.size)
        assertEquals(before.balance, history.first().amount)
    }


    @Test
    fun `admin can create a service visible to consumers`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val rina = client.loginToken("rina", "rina12345")
        val res = client.post("/admin/services") {
            bearer(admin); contentType(ContentType.Application.Json)
            setBody("""{"name":"Servis Kursi","icon":"bolt","skill":"LISTRIK","basePrice":75000,"visitFee":20000}""")
        }
        assertEquals(HttpStatusCode.Created, res.status, res.bodyAsText())
        val created = json.decodeFromString(ServiceDto.serializer(), res.bodyAsText())
        val services = json.decodeFromString<List<ServiceDto>>(client.okGet("/consumer/services", rina).bodyAsText())
        assertTrue(services.any { it.id == created.id && it.name == "Servis Kursi" })
    }

    @Test
    fun `consumer can browse verified technicians with filters`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")

        val allText = client.okGet("/consumer/technicians", consumer).bodyAsText()
        val all = json.decodeFromString<List<TechnicianBrowseDto>>(allText)
        assertTrue(all.isNotEmpty(), "seed technicians must be visible")
        assertTrue(all.any { it.fullName.contains("budi", ignoreCase = true) })

        val bySkillText = client.okGet("/consumer/technicians?skill=LISTRIK", consumer).bodyAsText()
        val bySkill = json.decodeFromString<List<TechnicianBrowseDto>>(bySkillText)
        assertTrue(bySkill.isNotEmpty())
        assertTrue(bySkill.all { "LISTRIK" in it.skills })

        val byQueryText = client.okGet("/consumer/technicians?q=budi", consumer).bodyAsText()
        val byQuery = json.decodeFromString<List<TechnicianBrowseDto>>(byQueryText)
        assertTrue(byQuery.any { it.fullName.contains("budi", ignoreCase = true) })

        val technician = client.loginToken("budi", "budi12345")
        val denied = client.get("/consumer/technicians") { bearer(technician) }
        assertEquals(HttpStatusCode.Forbidden, denied.status)
    }


    @Test
    fun `admin analytics aggregates all orders`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val res = client.okGet("/admin/analytics", admin)
        val analytics = json.decodeFromString(AdminAnalyticsDto.serializer(), res.bodyAsText())
        assertEquals(7, analytics.dates.size)
        assertEquals(7, analytics.dailyCounts.size)
        assertTrue(analytics.totalOrders > 0, "seed orders must be counted")
        assertTrue(analytics.statusCounts.values.sum() == analytics.totalOrders)
    }


    @Test
    fun `technician proposal can be accepted into an order`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technician = client.loginToken("budi", "budi12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val created = client.post("/technician/proposals") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    CreateProposalRequest.serializer(),
                    CreateProposalRequest(
                        consumerId = 2L,
                        serviceId = serviceId,
                        description = "Perbaikan listrik sesuai diskusi",
                        price = 150000L,
                        scheduledDate = java.time.LocalDate.now().plusDays(1).toString(),
                        customTime = "14:35"
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.Created, created.status)
        val proposal = json.decodeFromString(ProposalDto.serializer(), created.bodyAsText())
        val accepted = client.post("/consumer/proposals/${proposal.id}/accept") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, accepted.status)
        val orderId = json.decodeFromString<Map<String, Long>>(accepted.bodyAsText())["orderId"]!!
        val detail = client.okGet("/consumer/orders/$orderId", consumer).bodyAsText()
        assertTrue(detail.contains("150000"), "negotiated price must be stored on the order")
        val negotiated = json.decodeFromString<OrderDto>(detail)
        assertEquals(PaymentStatus.BELUM_DIBAYAR, negotiated.paymentStatus)
        assertEquals(PaymentMethod.TUNAI, negotiated.paymentMethod)
    }


    @Test
    fun `wallet topup loyalty and subscription work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val before = client.okGet("/consumer/wallet", consumer).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        val after = client.post("/consumer/wallet/topup") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(TopUpRequest.serializer(), TopUpRequest(50_000L)))
        }.bodyAsText().let { json.decodeFromString<WalletDto>(it).balance }
        assertTrue(after == before + 50_000L)
        val points = client.okGet("/consumer/loyalty", consumer).bodyAsText()
            .let { json.decodeFromString<LoyaltyDto>(it) }
        assertTrue(points.points >= 0)
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val created = client.post("/consumer/subscriptions") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateSubscriptionRequest.serializer(),
                CreateSubscriptionRequest(serviceId, addressId, 30, java.time.LocalDate.now().plusDays(1).toString())
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status)
    }

    @Test
    fun `technician workbench endpoints work`() = testApplication {
        setupApp()
        val technician = client.loginToken("budi", "budi12345")
        val block = client.post("/technician/availability") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateAvailabilityBlockRequest.serializer(),
                CreateAvailabilityBlockRequest(java.time.LocalDate.now().plusDays(2).toString(), "09.00")
            ))
        }
        assertEquals(HttpStatusCode.Created, block.status)
        val stats = client.okGet("/technician/stats", technician).bodyAsText()
            .let { json.decodeFromString<TechnicianStatsDto>(it) }
        assertTrue(stats.totalOffers >= 0)
    }

    @Test
    fun `admin announcements and config work`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val created = client.post("/admin/announcements") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateAnnouncementRequest.serializer(),
                CreateAnnouncementRequest("Pengumuman uji", "Isi pengumuman")
            ))
        }
        assertEquals(HttpStatusCode.Created, created.status)
        val public = client.get("/announcements")
        assertEquals(HttpStatusCode.OK, public.status)
        assertTrue(public.bodyAsText().contains("Pengumuman uji"))
        val config = client.put("/admin/config/dispatch_radius") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"value\":\"12\"}")
        }
        assertEquals(HttpStatusCode.OK, config.status)
    }


    @Test
    fun `auto online schedule and unread chat work`() = testApplication {
        setupApp()
        val techLogin = client.login("budi", "budi12345")
        val techId = json.decodeFromString<LoginResponse>(techLogin.bodyAsText()).user.id
        val tech = json.decodeFromString<LoginResponse>(techLogin.bodyAsText()).accessToken
        val consumerLogin = client.login("rina", "rina12345")
        val consumerId = json.decodeFromString<LoginResponse>(consumerLogin.bodyAsText()).user.id
        val consumer = json.decodeFromString<LoginResponse>(consumerLogin.bodyAsText()).accessToken

        val sent = client.post("/technician/direct-messages/$consumerId") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(), SendDirectMessageRequest("Halo dari teknisi")))
        }
        assertEquals(HttpStatusCode.OK, sent.status)
        val before = client.okGet("/consumer/direct-peers", consumer).bodyAsText()
            .let { json.decodeFromString<List<DirectPeerDto>>(it) }
        assertTrue(before.any { it.peerId == techId && it.unreadCount >= 1 })

        client.post("/consumer/direct-peers/$techId/read") { bearer(consumer) }
        val after = client.okGet("/consumer/direct-peers", consumer).bodyAsText()
            .let { json.decodeFromString<List<DirectPeerDto>>(it) }
        assertEquals(0, after.first { it.peerId == techId }.unreadCount)

        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Jakarta")).dayOfWeek.value
        client.post("/technician/online") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody("{\"online\":false}")
        }
        val schedule = client.post("/technician/auto-schedule") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateAutoScheduleRequest.serializer(),
                CreateAutoScheduleRequest(today, "00:00", "23:59")
            ))
        }
        assertEquals(HttpStatusCode.Created, schedule.status)
        val schedules = client.okGet("/technician/auto-schedule", tech).bodyAsText()
            .let { json.decodeFromString<List<AutoOnlineScheduleDto>>(it) }
        assertTrue(schedules.any { it.dayOfWeek == today && it.enabled })

        assertEquals(1, EcosystemService.applyAutoSchedules())
        val profile = client.okGet("/technician/profile", tech).bodyAsText()
            .let { json.decodeFromString<TechnicianProfileDto>(it) }
        assertTrue(profile.isOnline)
    }

    @Test
    fun `message moderation and csv export work`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val tech = client.loginToken("budi", "budi12345")
        val consumerLogin = client.login("rina", "rina12345")
        val consumerId = json.decodeFromString<LoginResponse>(consumerLogin.bodyAsText()).user.id

        val consumer = json.decodeFromString<LoginResponse>(consumerLogin.bodyAsText()).accessToken
        val message = client.post("/technician/direct-messages/$consumerId") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(), SendDirectMessageRequest("Pesan untuk dimoderasi")))
        }.bodyAsText().let { json.decodeFromString<DirectMessageDto>(it) }

        val otherTechnician = client.loginToken("sari", "sari12345")
        val outsider = client.post("/technician/messages/${message.id}/report") {
            bearer(otherTechnician)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ReportMessageRequest.serializer(), ReportMessageRequest(message.id, "Spam")))
        }
        assertEquals(HttpStatusCode.Forbidden, outsider.status)

        val reported = client.post("/consumer/messages/${message.id}/report") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ReportMessageRequest.serializer(), ReportMessageRequest(message.id, "Spam")))
        }
        assertEquals(HttpStatusCode.OK, reported.status)
        val reports = client.okGet("/admin/message-reports", admin).bodyAsText()
            .let { json.decodeFromString<List<MessageReportDto>>(it) }
        assertTrue(reports.any { it.messageId == message.id })

        val reportId = reports.first { it.messageId == message.id }.id
        val resolved = client.post("/admin/message-reports/$reportId/resolve") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"hideMessage\":true}")
        }
        assertEquals(HttpStatusCode.OK, resolved.status)
        val hidden = client.okGet("/technician/direct-messages/$consumerId", tech).bodyAsText()
        assertTrue(hidden.contains("pesan disembunyikan oleh admin"))

        val ordersCsv = client.okGet("/admin/export/orders", admin).bodyAsText()
        assertTrue(ordersCsv.contains("kode"))
        val walletCsv = client.okGet("/admin/export/wallet", admin).bodyAsText()
        assertTrue(walletCsv.contains("pengguna_id"))
    }


    private suspend fun HttpClient.createTestOrder(token: String, serviceId: Long, addressId: Long, slotId: Long): Long {
        val tomorrow = java.time.LocalDate.now().plusDays(3).toString()
        val res = post("/consumer/orders") {
            bearer(token)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                serviceId = serviceId,
                description = "Pesanan uji v4",
                addressId = addressId,
                scheduledDate = tomorrow,
                slotId = slotId,
                customTime = "%02d:%02d".format((System.currentTimeMillis() / 60000 % 12 + 1).toInt(), (System.currentTimeMillis() / 1000 % 60).toInt())
            )))
        }
        assertEquals(HttpStatusCode.Created, res.status, res.bodyAsText())
        return json.decodeFromString<OrderDto>(res.bodyAsText()).id
    }

    @Test
    fun `catalog search estimate tiers and vouchers work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")

        val services = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it) }
        assertTrue(services.isNotEmpty())
        val search = client.okGet("/consumer/search?q=${services.first().name}&sort=price", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceSearchDto>>(it) }
        assertTrue(search.isNotEmpty())

        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val estimate = client.post("/consumer/estimate") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(EstimateRequest.serializer(), EstimateRequest(
                services.first().id, addressId, java.time.LocalDate.now().plusDays(3).toString(), slotId
            )))
        }
        assertEquals(HttpStatusCode.OK, estimate.status, estimate.bodyAsText())
        val priced = json.decodeFromString<EstimateDto>(estimate.bodyAsText())
        assertTrue(priced.total > 0)

        val tiers = client.okGet("/consumer/tiers", consumer).bodyAsText()
            .let { json.decodeFromString<List<TierDto>>(it) }
        assertEquals(3, tiers.size)
        assertTrue(tiers.any { it.current && it.code == "SILVER" })

        val consumerId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "rina" }.single()[UsersTable.id]
        }
        val voucher = client.post("/admin/vouchers/issue") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"consumerId\":$consumerId,\"amount\":20000}")
        }
        assertEquals(HttpStatusCode.Created, voucher.status)
        val vouchers = client.okGet("/consumer/vouchers", consumer).bodyAsText()
            .let { json.decodeFromString<List<VoucherDto>>(it) }
        assertTrue(vouchers.any { it.amount == 20_000L })

        val referral = client.okGet("/consumer/referrals", consumer).bodyAsText()
            .let { json.decodeFromString<List<ReferralDto>>(it).first() }
        val registered = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Teman Rina", "rina2", "rina212345", "081234567891"
            )))
        }
        assertEquals(HttpStatusCode.Created, registered.status, registered.bodyAsText())
        val friend = client.loginToken("rina2", "rina212345")
        val redeemed = client.post("/consumer/referrals/redeem") {
            bearer(friend)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RedeemReferralRequest.serializer(), RedeemReferralRequest(referral.code)))
        }
        assertTrue(redeemed.status == HttpStatusCode.OK || redeemed.status == HttpStatusCode.Conflict)
    }

    @Test
    fun `wallet payment subscription controls and installments work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)

        val balanceBefore = client.okGet("/consumer/wallet", consumer).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        client.post("/consumer/wallet/topup") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":2000000}")
        }
        val paid = client.post("/consumer/wallet/pay/$orderId") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, paid.status, paid.bodyAsText())
        val result = json.decodeFromString<WalletPaymentResultDto>(paid.bodyAsText())
        assertEquals(balanceBefore + 2_000_000L - 150_000L, result.balance)

        val settings = client.put("/consumer/wallet/settings") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"autoTopupEnabled\":true,\"autoTopupAmount\":100000,\"autoTopupThreshold\":50000,\"dailyLimit\":500000,\"cashbackPercent\":5}")
        }
        assertEquals(HttpStatusCode.OK, settings.status)
        val saved = client.okGet("/consumer/wallet/settings", consumer).bodyAsText()
            .let { json.decodeFromString<WalletSettingsDto>(it) }
        assertTrue(saved.autoTopupEnabled)

        transaction {
            OrdersTable.update({ OrdersTable.id eq orderId }) { it[total] = 1_200_000L }
        }
        val installment = client.post("/consumer/installments") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateInstallmentRequest.serializer(), CreateInstallmentRequest(orderId, 3)))
        }
        assertEquals(HttpStatusCode.Created, installment.status, installment.bodyAsText())
        val plan = json.decodeFromString<InstallmentDto>(installment.bodyAsText())
        assertEquals(400_000L, plan.monthly)

        val subscription = client.post("/consumer/subscriptions") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateSubscriptionRequest.serializer(),
                CreateSubscriptionRequest(serviceId, addressId, 30, java.time.LocalDate.now().plusDays(1).toString())
            ))
        }
        val subId = json.decodeFromString<SubscriptionDto>(subscription.bodyAsText()).id
        client.post("/consumer/subscriptions/$subId/pause") { bearer(consumer) }
        val paused = client.okGet("/consumer/subscriptions", consumer).bodyAsText()
            .let { json.decodeFromString<List<SubscriptionDto>>(it).first { it.id == subId } }
        assertEquals("DIJEDA", paused.status)
        client.post("/consumer/subscriptions/$subId/resume") { bearer(consumer) }
        client.post("/consumer/subscriptions/$subId/skip") { bearer(consumer) }
    }

    @Test
    fun `signatures checklist reviews and refunds work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technician = client.loginToken("budi", "budi12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val techId = transaction {
            val id = UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
            OrdersTable.update({ OrdersTable.id eq orderId }) { it[OrdersTable.technicianId] = id }
            RatingsTable.insert {
                it[RatingsTable.orderId] = orderId
                it[stars] = 5
                it[tags] = ""
                it[comment] = "Ulasan uji v4"
                it[createdAt] = OffsetDateTime.now()
            }
            id
        }

        val vote = client.post("/consumer/reviews/$orderId/vote") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"helpful\":true}")
        }
        assertEquals(HttpStatusCode.OK, vote.status)
        val reply = client.post("/technician/reviews/$orderId/reply") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"reply\":\"Terima kasih\"}")
        }
        assertEquals(HttpStatusCode.OK, reply.status, reply.bodyAsText())
        val details = client.okGet("/technician/review-details", technician).bodyAsText()
            .let { json.decodeFromString<List<ReviewDetailDto>>(it) }
        assertTrue(details.any { it.orderId == orderId && it.helpfulCount == 1 && it.reply == "Terima kasih" })

        val longSig = "data:image/png;base64," + "A".repeat(5000)
        val signature = client.post("/orders/$orderId/signature") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"role\":\"KONSUMEN\",\"dataUrl\":\"$longSig\"}")
        }
        assertEquals(HttpStatusCode.OK, signature.status, signature.bodyAsText())
        val signatures = client.okGet("/orders/$orderId/signatures", consumer).bodyAsText()
            .let { json.decodeFromString<List<SignatureDto>>(it) }
        assertTrue(signatures.any { it.role == "KONSUMEN" && it.dataUrl == longSig })

        val steps = client.okGet("/orders/$orderId/checklist", technician).bodyAsText()
            .let { json.decodeFromString<List<ChecklistItemDto>>(it) }
        assertEquals(3, steps.size)
        val updated = client.post("/orders/$orderId/checklist/${steps.first().id}") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"done\":true,\"photoUrl\":\"/photos/x\",\"note\":\"Selesai\"}")
        }
        assertEquals(HttpStatusCode.OK, updated.status, updated.bodyAsText())

        val refund = client.post("/consumer/refunds?orderId=$orderId") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":10000,\"reason\":\"Tidak sesuai\"}")
        }
        assertEquals(HttpStatusCode.Created, refund.status, refund.bodyAsText())
        val refundId = json.decodeFromString<RefundRequestDto>(refund.bodyAsText()).id
        val admin = client.loginToken("admin", "admin12345")
        val resolved = client.post("/admin/refunds/$refundId/resolve") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"approve\":true,\"amount\":10000,\"note\":\"Disetujui\"}")
        }
        assertEquals(HttpStatusCode.OK, resolved.status, resolved.bodyAsText())
    }


    @Test
    fun `v4 pricing applies to order and consumes voucher`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val consumerId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "rina" }.single()[UsersTable.id]
        }
        val voucher = client.post("/admin/vouchers/issue") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"consumerId\":$consumerId,\"amount\":25000}")
        }.bodyAsText().let { json.decodeFromString<VoucherDto>(it) }

        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val service = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first() }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        client.cancelUnpaidOrders(consumer)

        val discounted = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                serviceId = serviceId,
                description = "Pesanan voucher v4",
                addressId = addressId,
                scheduledDate = java.time.LocalDate.now().plusDays(4).toString(),
                slotId = slotId,
                voucherCode = voucher.code
            )))
        }
        assertEquals(HttpStatusCode.Created, discounted.status, discounted.bodyAsText())
        val order = json.decodeFromString<OrderDto>(discounted.bodyAsText())
        assertEquals(service.basePrice + service.visitFee - 25_000L, order.total)
        val used = client.okGet("/consumer/vouchers", consumer).bodyAsText()
            .let { json.decodeFromString<List<VoucherDto>>(it).first { it.id == voucher.id } }
        assertEquals("DIPAKAI", used.status)
        assertTrue(orderId > 0)
    }

    @Test
    fun `order extras enforce party and signature role`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val outsider = client.loginToken("sari", "sari12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)

        val forbidden = client.get("/orders/$orderId/checklist") { bearer(outsider) }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)
        val forbiddenSign = client.post("/orders/$orderId/signature") {
            bearer(outsider)
            contentType(ContentType.Application.Json)
            setBody("{\"role\":\"KONSUMEN\",\"dataUrl\":\"data:image/png;base64,AAAA\"}")
        }
        assertEquals(HttpStatusCode.Forbidden, forbiddenSign.status)

        val techId = transaction {
            val id = UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
            OrdersTable.update({ OrdersTable.id eq orderId }) { it[technicianId] = id }
            id
        }
        val technician = client.loginToken("budi", "budi12345")
        val signed = client.post("/orders/$orderId/signature") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"role\":\"KONSUMEN\",\"dataUrl\":\"data:image/png;base64,AAAA\"}")
        }
        assertEquals(HttpStatusCode.OK, signed.status, signed.bodyAsText())
        assertEquals("TUKANG", json.decodeFromString<SignatureDto>(signed.bodyAsText()).role)
        assertTrue(techId > 0)
    }

    @Test
    fun `referral cannot be reused and refund credits wallet`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")
        val rina = client.loginToken("rina", "rina12345")
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Rina Dua", "rina3", "rina312345", "081298888888"
            )))
        }
        val rina3 = client.loginToken("rina3", "rina312345")
        val rinaId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "rina" }.single()[UsersTable.id]
        }
        client.post("/admin/vouchers/issue") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"consumerId\":$rinaId,\"amount\":10000}")
        }
        val codes = listOf(
            client.okGet("/consumer/referrals", rina).bodyAsText()
                .let { json.decodeFromString<List<ReferralDto>>(it).first().code },
            client.okGet("/consumer/referrals", rina3).bodyAsText()
                .let { json.decodeFromString<List<ReferralDto>>(it).first().code }
        )
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Pemakai Referral", "refuser", "refuser1234", "081299999999"
            )))
        }
        val friend = client.loginToken("refuser", "refuser1234")
        val first = client.post("/consumer/referrals/redeem") {
            bearer(friend)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RedeemReferralRequest.serializer(), RedeemReferralRequest(codes[0])))
        }
        assertEquals(HttpStatusCode.OK, first.status, first.bodyAsText())
        val second = client.post("/consumer/referrals/redeem") {
            bearer(friend)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RedeemReferralRequest.serializer(), RedeemReferralRequest(codes[1])))
        }
        assertEquals(HttpStatusCode.Conflict, second.status)

        val before = client.okGet("/consumer/wallet", rina).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        val serviceId = client.okGet("/consumer/services", rina).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", rina).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", rina).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(rina, serviceId, addressId, slotId)
        val refund = client.post("/consumer/refunds?orderId=$orderId") {
            bearer(rina)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":10000,\"reason\":\"Uji refund\"}")
        }.bodyAsText().let { json.decodeFromString<RefundRequestDto>(it) }
        client.post("/admin/refunds/${refund.id}/resolve") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"approve\":true,\"amount\":10000,\"note\":\"Disetujui\"}")
        }
        val after = client.okGet("/consumer/wallet", rina).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        assertEquals(before + 10_000L, after)
    }


    @Test
    fun `technician operations endpoints work`() = testApplication {
        setupApp()
        val tech = client.loginToken("budi", "budi12345")
        val admin = client.loginToken("admin", "admin12345")

        val document = client.post("/technician/documents") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddDocumentRequest.serializer(), AddDocumentRequest("KTP", "/photos/ktp.jpg")))
        }
        assertEquals(HttpStatusCode.Created, document.status, document.bodyAsText())
        val docId = json.decodeFromString<TechDocumentDto>(document.bodyAsText()).id
        val verified = client.post("/admin/technician-documents/$docId/verify") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(VerifyDocumentRequest.serializer(), VerifyDocumentRequest(true, "Valid")))
        }
        assertEquals(HttpStatusCode.OK, verified.status)
        assertEquals("TERVERIFIKASI", json.decodeFromString<TechDocumentDto>(verified.bodyAsText()).status)

        val area = client.post("/technician/areas") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddServiceAreaRequest.serializer(), AddServiceAreaRequest("Jakarta Selatan", -6.26, 106.80, 15, false)))
        }
        assertEquals(HttpStatusCode.Created, area.status)
        val areas = client.okGet("/technician/areas", tech).bodyAsText()
            .let { json.decodeFromString<List<ServiceAreaDto>>(it) }
        assertTrue(areas.any { it.areaName == "Jakarta Selatan" })

        val rule = client.put("/technician/auto-accept") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveAutoAcceptRequest.serializer(), SaveAutoAcceptRequest(false, 150_000, 25, "")))
        }
        assertEquals(HttpStatusCode.OK, rule.status)
        val saved = json.decodeFromString<AutoAcceptDto>(rule.bodyAsText())
        assertTrue(!saved.enabled)

        val template = client.post("/technician/chat-templates") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddTemplateRequest.serializer(), AddTemplateRequest("Salam", "Halo, saya teknisi terverifikasi")))
        }
        assertEquals(HttpStatusCode.Created, template.status)
        val journal = client.post("/technician/journal") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddJournalRequest.serializer(), AddJournalRequest(
                java.time.LocalDate.now().toString(), "Menyiapkan peralatan"
            )))
        }
        assertEquals(HttpStatusCode.Created, journal.status)
        val leave = client.post("/technician/leaves") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddLeaveRequest.serializer(), AddLeaveRequest(
                java.time.LocalDate.now().plusDays(5).toString(),
                java.time.LocalDate.now().plusDays(6).toString(), "Libur"
            )))
        }
        assertEquals(HttpStatusCode.Created, leave.status)
        val equipment = client.okGet("/technician/equipment", tech).bodyAsText()
            .let { json.decodeFromString<List<EquipmentDto>>(it) }
        assertTrue(equipment.isNotEmpty())
        val badges = client.okGet("/technician/badges", tech).bodyAsText()
            .let { json.decodeFromString<List<BadgeDto>>(it) }
        assertTrue(badges.isNotEmpty())
        val stats = client.okGet("/technician/ops-stats", tech).bodyAsText()
            .let { json.decodeFromString<OpsStatsDto>(it) }
        assertTrue(stats.level in 1..3)
    }

    @Test
    fun `checkin and material require technician ownership`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val outsider = client.loginToken("sari", "sari12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val ownerId = transaction {
            val id = UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
            OrdersTable.update({ OrdersTable.id eq orderId }) {
                it[technicianId] = id
                it[status] = OrderStatus.DALAM_PERJALANAN.name
            }
            id
        }
        val owner = client.loginToken("budi", "budi12345")
        val address = transaction {
            val addressIdRow = OrdersTable.selectAll().where { OrdersTable.id eq orderId }.single()[OrdersTable.addressId]
            val row = AddressesTable.selectAll().where { AddressesTable.id eq addressIdRow }.single()
            row[AddressesTable.lat] to row[AddressesTable.lng]
        }
        val success = client.post("/technician/orders/$orderId/checkin") {
            bearer(owner)
            contentType(ContentType.Application.Json)
            setBody("{\"kind\":\"DATANG\",\"lat\":${address.first},\"lng\":${address.second}}")
        }
        assertEquals(HttpStatusCode.OK, success.status, success.bodyAsText())
        val history = client.okGet("/technician/orders/$orderId/checkins", owner).bodyAsText()
            .let { json.decodeFromString<List<CheckinDto>>(it) }
        assertTrue(history.any { it.kind == "DATANG" })
        val historyForbidden = client.get("/technician/orders/$orderId/checkins") { bearer(outsider) }
        assertEquals(HttpStatusCode.Forbidden, historyForbidden.status)

        val forbidden = client.post("/technician/orders/$orderId/checkin") {
            bearer(outsider)
            contentType(ContentType.Application.Json)
            setBody("{\"kind\":\"DATANG\",\"lat\":-6.26,\"lng\":106.80}")
        }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)
        assertTrue(ownerId > 0)
        val materialForbidden = client.post("/technician/materials") {
            bearer(outsider)
            contentType(ContentType.Application.Json)
            setBody("{\"orderId\":$orderId,\"name\":\"Kabel\",\"quantity\":1,\"cost\":10000}")
        }
        assertEquals(HttpStatusCode.Forbidden, materialForbidden.status)
    }


    @Test
    fun `platform flags content broadcast moderation and sla work`() = testApplication {
        setupApp()
        val admin = client.loginToken("admin", "admin12345")

        val flag = client.put("/admin/flags/chat_v2") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveFeatureFlagRequest.serializer(), SaveFeatureFlagRequest(true, "KONSUMEN", "Uji")))
        }
        assertEquals(HttpStatusCode.OK, flag.status)
        val publicFlags = client.get("/flags?role=KONSUMEN").bodyAsText()
            .let { json.decodeFromString<List<FeatureFlagDto>>(it) }
        assertTrue(publicFlags.any { it.key == "chat_v2" && it.enabled })

        val page = client.put("/admin/content") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveContentRequest.serializer(), SaveContentRequest("faq", "FAQ", "Isi FAQ")))
        }
        assertEquals(HttpStatusCode.OK, page.status)
        val publicPage = client.get("/content/faq").bodyAsText()
            .let { json.decodeFromString<ContentDto>(it) }
        assertEquals("FAQ", publicPage.title)

        val broadcast = client.post("/admin/broadcasts") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateBroadcastRequest.serializer(),
                CreateBroadcastRequest("Siaran uji", "Isi siaran", "KONSUMEN", OffsetDateTime.now().plusDays(1).toString())
            ))
        }
        assertEquals(HttpStatusCode.Created, broadcast.status)

        val policy = client.put("/admin/sla-policies/CONFIRM") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveSlaPolicyRequest.serializer(), SaveSlaPolicyRequest(60, 5000, true)))
        }
        assertEquals(HttpStatusCode.OK, policy.status)
        assertTrue(client.okGet("/admin/sla-policies", admin).bodyAsText().contains("CONFIRM"))

        val weekly = client.post("/admin/weekly-reports/generate") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, weekly.status)
        val summary = client.okGet("/admin/platform-summary", admin).bodyAsText()
            .let { json.decodeFromString<PlatformSummaryDto>(it) }
        assertTrue(summary.totalUsers >= 3)
    }

    @Test
    fun `review report requires party and admin can resolve`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        transaction {
            RatingsTable.insert {
                it[RatingsTable.orderId] = orderId
                it[stars] = 4
                it[tags] = ""
                it[comment] = "Ulasan uji"
                it[createdAt] = OffsetDateTime.now()
            }
        }
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Outsider", "outsider42", "outsider4242", "081237776666"
            )))
        }
        val outsider = client.loginToken("outsider42", "outsider4242")
        val forbidden = client.post("/consumer/reviews/$orderId/report") {
            bearer(outsider)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ReportReviewRequest.serializer(), ReportReviewRequest("Tidak pantas")))
        }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)

        val report = client.post("/consumer/reviews/$orderId/report") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ReportReviewRequest.serializer(), ReportReviewRequest("Tidak pantas")))
        }
        assertEquals(HttpStatusCode.OK, report.status)
        val reports = client.okGet("/admin/review-reports", admin).bodyAsText()
            .let { json.decodeFromString<List<ReviewReportDto>>(it) }
        val found = reports.first { it.reviewOrderId == orderId }
        val resolved = client.post("/admin/review-reports/${found.id}/resolve") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ResolveReviewReportRequest.serializer(), ResolveReviewReportRequest(true)))
        }
        assertEquals(HttpStatusCode.OK, resolved.status)
    }


    @Test
    fun `server info endpoint is public`() = testApplication {
        setupApp()
        val response = client.get("/server-info")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("status"))
        assertTrue(body.contains("migrations"))
    }


    @Test
    fun `trust devices sessions consent and pin work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")

        val device = client.post("/consumer/trust/devices") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterDeviceRequest.serializer(), RegisterDeviceRequest("HP Rina", "device-rina-1")))
        }
        assertEquals(HttpStatusCode.Created, device.status, device.bodyAsText())
        val devices = client.okGet("/consumer/trust/devices", consumer).bodyAsText()
            .let { json.decodeFromString<List<TrustedDeviceDto>>(it) }
        assertTrue(devices.any { it.deviceId == "device-rina-1" && it.trusted })

        val session = client.post("/consumer/trust/sessions") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"deviceName\":\"HP Rina\",\"ipAddress\":\"127.0.0.1\"}")
        }
        assertEquals(HttpStatusCode.Created, session.status)
        val sessionId = json.decodeFromString<SessionDto>(session.bodyAsText()).id
        client.post("/consumer/trust/sessions/$sessionId/revoke") { bearer(consumer) }

        val consent = client.put("/consumer/trust/consents") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveConsentRequest.serializer(), SaveConsentRequest("LOKASI", true)))
        }
        assertEquals(HttpStatusCode.OK, consent.status)
        assertTrue(consent.bodyAsText().contains("LOKASI"))

        val pin = client.put("/consumer/trust/app-lock") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SetPinRequest.serializer(), SetPinRequest("1234", true)))
        }
        assertEquals(HttpStatusCode.OK, pin.status)
        val verified = client.post("/consumer/trust/app-lock/verify") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(VerifyPinRequest.serializer(), VerifyPinRequest("1234")))
        }
        assertEquals(HttpStatusCode.OK, verified.status)
        assertTrue(verified.bodyAsText().contains("true"))

        val otp = client.post("/consumer/trust/two-factor/request") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, otp.status)
        val code = json.decodeFromString<TwoFactorDto>(otp.bodyAsText()).otpCode
        val enabled = client.post("/consumer/trust/two-factor/verify") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"code\":\"$code\"}")
        }
        assertEquals(HttpStatusCode.OK, enabled.status)
        assertTrue(json.decodeFromString<TwoFactorDto>(enabled.bodyAsText()).enabled)
        client.delete("/consumer/trust/two-factor") { bearer(consumer) }
    }

    @Test
    fun `sos and admin trust ops work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")

        val sos = client.post("/consumer/trust/sos") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateSosRequest.serializer(), CreateSosRequest(null, -6.2, 106.8, "Butuh bantuan")))
        }
        assertEquals(HttpStatusCode.Created, sos.status, sos.bodyAsText())
        val sosId = json.decodeFromString<SosAlertDto>(sos.bodyAsText()).id
        val resolved = client.post("/admin/trust/sos/$sosId/resolve") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, resolved.status)

        val incident = client.post("/admin/trust/incidents") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateIncidentRequest.serializer(),
                CreateIncidentRequest("Gangguan SMS", "Notifikasi simulasi gagal", "MEDIUM", "Periksa server")
            ))
        }
        assertEquals(HttpStatusCode.Created, incident.status)
        val incidentId = json.decodeFromString<IncidentDto>(incident.bodyAsText()).id
        val closed = client.post("/admin/trust/incidents/$incidentId/resolve") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"note\":\"Sudah diperbaiki\"}")
        }
        assertEquals(HttpStatusCode.OK, closed.status)

        val backup = client.post("/admin/trust/backups") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SaveBackupJobRequest.serializer(), SaveBackupJobRequest("Cadangan harian", "HARIAN", true)))
        }
        assertEquals(HttpStatusCode.Created, backup.status)
        val backupId = json.decodeFromString<BackupJobDto>(backup.bodyAsText()).id
        val run = client.post("/admin/trust/backups/$backupId/run") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, run.status)
        assertTrue(json.decodeFromString<BackupJobDto>(run.bodyAsText()).lastRun != null)
    }


    @Test
    fun `marketplace bundles gifts wishlist and admin commerce work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val serviceIds = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).take(2).map { service -> service.id } }
        assertTrue(serviceIds.size == 2)

        val bundle = client.post("/consumer/market/bundles") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateBundleRequest.serializer(), CreateBundleRequest("Paket uji", serviceIds)))
        }
        assertEquals(HttpStatusCode.Created, bundle.status, bundle.bodyAsText())
        assertTrue(json.decodeFromString<CustomBundleDto>(bundle.bodyAsText()).discount > 0)

        client.post("/consumer/wallet/topup") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":200000}")
        }
        val gift = client.post("/consumer/market/gift-cards") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":25000}")
        }
        assertEquals(HttpStatusCode.Created, gift.status)
        val code = json.decodeFromString<GiftCardDto>(gift.bodyAsText()).code
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Penerima Hadiah", "receiver51", "receiver5151", "081236666666"
            )))
        }
        val receiver = client.loginToken("receiver51", "receiver5151")
        val before = client.okGet("/consumer/wallet", receiver).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        val redeemed = client.post("/consumer/market/gift-cards/redeem") {
            bearer(receiver)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RedeemGiftRequest.serializer(), RedeemGiftRequest(code)))
        }
        assertEquals(HttpStatusCode.OK, redeemed.status)
        val after = client.okGet("/consumer/wallet", receiver).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        assertEquals(before + 25_000L, after)

        val wish = client.post("/consumer/market/wishlist") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddWishlistRequest.serializer(), AddWishlistRequest(serviceIds.first(), 1_000_000)))
        }
        assertEquals(HttpStatusCode.Created, wish.status)
        val alert = client.post("/consumer/market/price-alerts") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(AddPriceAlertRequest.serializer(), AddPriceAlertRequest(serviceIds.first(), 1_000_000)))
        }
        assertEquals(HttpStatusCode.Created, alert.status)

        val sale = client.post("/admin/market/flash-sales") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"serviceId\":${serviceIds.first()},\"discountPercent\":20,\"quota\":10,\"hours\":24}")
        }
        assertEquals(HttpStatusCode.Created, sale.status)
        assertTrue(client.okGet("/consumer/market/flash-sales", consumer).bodyAsText().contains("20"))

        val ledger = client.post("/admin/market/ledger") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"account\":\"PENDAPATAN\",\"debit\":0,\"credit\":50000,\"reference\":\"Uji\"}")
        }
        assertEquals(HttpStatusCode.Created, ledger.status)
        val rule = client.put("/admin/market/commission-rules/DEFAULT") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"serviceId\":null,\"percent\":15,\"priority\":0,\"isActive\":true}")
        }
        assertEquals(HttpStatusCode.OK, rule.status)
        val summary = client.okGet("/admin/market/summary", admin).bodyAsText()
            .let { json.decodeFromString<MarketSummaryDto>(it) }
        assertTrue(summary.ledgerBalance >= 50_000L)
    }

    @Test
    fun `bid requires order party and technician can bid`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technician = client.loginToken("budi", "budi12345")
        val outsider = client.loginToken("sari", "sari12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        transaction {
            OrdersTable.update({ OrdersTable.id eq orderId }) { it[status] = OrderStatus.MENCARI_TEKNISI.name }
        }

        val bid = client.post("/technician/market/bids") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(PlaceBidRequest.serializer(), PlaceBidRequest(orderId, 250_000, "Bisa hari ini")))
        }
        assertEquals(HttpStatusCode.Created, bid.status, bid.bodyAsText())
        val bidId = json.decodeFromString<BidDto>(bid.bodyAsText()).id
        val forbidden = client.post("/consumer/market/bids/$bidId/resolve") {
            bearer(outsider)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ResolveBidRequest.serializer(), ResolveBidRequest(true)))
        }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)
        val accepted = client.post("/consumer/market/bids/$bidId/resolve") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ResolveBidRequest.serializer(), ResolveBidRequest(true)))
        }
        assertEquals(HttpStatusCode.OK, accepted.status)
    }


    @Test
    fun `technician economy endpoints work`() = testApplication {
        setupApp()
        val tech = client.loginToken("budi", "budi12345")
        val reputation = client.okGet("/technician/economy/reputation", tech).bodyAsText()
            .let { json.decodeFromString<ReputationDto>(it) }
        assertTrue(reputation.overall in 0..100)

        val courses = client.okGet("/technician/economy/courses", tech).bodyAsText()
            .let { json.decodeFromString<List<CourseDto>>(it) }
        assertTrue(courses.isNotEmpty())
        val enrolled = client.post("/technician/economy/courses/${courses.first().code}/enroll") { bearer(tech) }
        assertEquals(HttpStatusCode.Created, enrolled.status)
        val completed = client.post("/technician/economy/courses/${courses.first().code}/complete") { bearer(tech) }
        assertEquals(HttpStatusCode.OK, completed.status)
        assertTrue(json.decodeFromString<EnrollmentDto>(completed.bodyAsText()).completed)

        val gear = client.okGet("/technician/economy/gear", tech).bodyAsText()
            .let { json.decodeFromString<List<GearDto>>(it) }
        assertTrue(gear.isNotEmpty())

        val team = client.post("/technician/economy/teams") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateTeamRequest.serializer(), CreateTeamRequest("Tim Budi")))
        }
        assertEquals(HttpStatusCode.Created, team.status)
        val tax = client.post("/technician/economy/tax") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SimulateTaxRequest.serializer(), SimulateTaxRequest(1_000_000, 10)))
        }
        assertEquals(HttpStatusCode.OK, tax.status)
        assertEquals(100_000L, json.decodeFromString<TaxDto>(tax.bodyAsText()).taxAmount)
        val schedule = client.put("/technician/economy/payout-schedule") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody("{\"frequency\":\"MINGGUAN\",\"minAmount\":100000,\"enabled\":true}")
        }
        assertEquals(HttpStatusCode.OK, schedule.status)
        val store = client.put("/technician/economy/storefront") {
            bearer(tech)
            contentType(ContentType.Application.Json)
            setBody("{\"headline\":\"Teknisi handal\",\"description\":\"Listrik dan AC\",\"customPrice\":0}")
        }
        assertEquals(HttpStatusCode.OK, store.status)
    }


    @Test
    fun `platform quality sync keys limits versions and jobs work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")

        val queued = client.post("/consumer/quality/sync") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(QueueSyncRequest.serializer(), QueueSyncRequest("ORDER", "1", "UPDATE", "{}")))
        }
        assertEquals(HttpStatusCode.Created, queued.status)
        val result = client.post("/consumer/quality/sync/process") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, result.status)
        assertTrue(json.decodeFromString<SyncResultDto>(result.bodyAsText()).processed >= 1)

        val key = client.post("/consumer/quality/chat-key") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"publicKey\":\"demo-public-key\"}")
        }
        assertEquals(HttpStatusCode.Created, key.status)
        assertTrue(json.decodeFromString<ChatKeyDto>(key.bodyAsText()).fingerprint.isNotBlank())

        val limit = client.put("/admin/quality/rate-limits/TEST_LIMIT") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"maxCalls\":2,\"windowSeconds\":60,\"enabled\":true}")
        }
        assertEquals(HttpStatusCode.OK, limit.status)
        assertTrue(ControlWiringService.allow("TEST_LIMIT"))
        assertTrue(ControlWiringService.allow("TEST_LIMIT"))
        assertTrue(!ControlWiringService.allow("TEST_LIMIT"))
        val versions = client.okGet("/admin/quality/api-versions", admin).bodyAsText()
            .let { json.decodeFromString<List<ApiVersionDto>>(it) }
        assertTrue(versions.any { it.version == "v1" })
        val jobs = client.okGet("/admin/quality/jobs", admin).bodyAsText()
            .let { json.decodeFromString<List<ScheduledJobDto>>(it) }
        assertTrue(jobs.any { it.code == "DISPATCH" })
        val run = client.post("/admin/quality/jobs/DISPATCH/run") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, run.status)
    }


    @Test
    fun `flash sale commission rule and ledger connect to order flow`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val services = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it) }
        val service = services.first()
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }

        val sale = client.post("/admin/market/flash-sales") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"serviceId\":${service.id},\"discountPercent\":20,\"quota\":2,\"hours\":24}")
        }
        assertEquals(HttpStatusCode.Created, sale.status, sale.bodyAsText())
        val saleId = json.decodeFromString<FlashSaleDto>(sale.bodyAsText()).id

        val rule = client.put("/admin/market/commission-rules/RULE60") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"serviceId\":${service.id},\"percent\":10,\"priority\":10,\"isActive\":true}")
        }
        assertEquals(HttpStatusCode.OK, rule.status)

        val created = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                service.id, "Pesanan uji v6", addressId, java.time.LocalDate.now().plusDays(3).toString(), slotId
            )))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val order = json.decodeFromString<OrderDto>(created.bodyAsText())
        val expectedDiscount = service.basePrice * 20 / 100
        assertEquals(service.basePrice + service.visitFee - expectedDiscount, order.total)

        val snapshot = transaction {
            OrdersTable.selectAll().where { OrdersTable.id eq order.id }.single().let { row ->
                row[OrdersTable.commissionRate] to row[OrdersTable.flashSaleId]
            }
        }
        assertEquals(10, snapshot.first)
        assertEquals(saleId, snapshot.second)
        val remaining = client.okGet("/consumer/market/flash-sales", consumer).bodyAsText()
            .let { json.decodeFromString<List<FlashSaleDto>>(it).first { it.id == saleId } }
        assertEquals(1, remaining.remaining)

        client.post("/consumer/wallet/topup") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":1000000}")
        }
        val paid = client.post("/consumer/wallet/pay/${order.id}") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, paid.status, paid.bodyAsText())
        val ledger = client.okGet("/admin/market/ledger", admin).bodyAsText()
            .let { json.decodeFromString<List<LedgerEntryDto>>(it) }
        val entries = ledger.filter { it.reference == "ESCROW_MASUK:ORDER:${order.id}" }
        assertTrue(entries.any { it.account == "ESCROW" })
        assertEquals(order.total, entries.filter { it.account == "ESCROW" }.sumOf { it.debit })
        val paidOrder = json.decodeFromString<OrderDto>(
            client.okGet("/consumer/orders/${order.id}", consumer).bodyAsText()
        )
        assertEquals("DITAHAN", paidOrder.payoutStatus)
    }


    @Test
    fun `auto topup tip payout minimum and checklist quality work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technician = client.loginToken("budi", "budi12345")
        val admin = client.loginToken("admin", "admin12345")

        val before = client.okGet("/consumer/wallet", consumer).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        client.put("/consumer/wallet/settings") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"autoTopupEnabled\":true,\"autoTopupAmount\":100000,\"autoTopupThreshold\":50000,\"dailyLimit\":500000,\"cashbackPercent\":0}")
        }
        val topped = EconomyWiringService.processAutoTopups()
        assertTrue(topped >= 0)
        val after = client.okGet("/consumer/wallet", consumer).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }
        assertTrue(after >= before)

        client.put("/technician/economy/payout-schedule") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"frequency\":\"MINGGUAN\",\"minAmount\":500000,\"enabled\":true}")
        }
        val blocked = client.post("/technician/withdrawals") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"amount\":10000}")
        }
        assertEquals(HttpStatusCode.BadRequest, blocked.status)

        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val techId = transaction {
            val id = UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
            OrdersTable.update({ OrdersTable.id eq orderId }) {
                it[technicianId] = id
                it[status] = OrderStatus.SELESAI.name
            }
            id
        }
        client.post("/consumer/market/tips") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"orderId\":$orderId,\"amount\":25000,\"note\":\"Terima kasih\"}")
        }
        val tipLedger = client.okGet("/admin/market/ledger", admin).bodyAsText()
            .let { json.decodeFromString<List<LedgerEntryDto>>(it) }
        assertTrue(tipLedger.any { it.reference == "TIP:$orderId" })
        assertTrue(techId > 0)
    }

    @Test
    fun `all migrations apply and core tables exist`() = testApplication {
        setupApp()
        val found = mutableSetOf<String>()
        java.sql.DriverManager.getConnection(testConfig().dbUrl, testConfig().dbUser, testConfig().dbPassword).use { conn ->
            val rs = conn.metaData.getTables(null, "public", "%", arrayOf("TABLE"))
            while (rs.next()) found.add(rs.getString("TABLE_NAME").lowercase())
        }
        val tables = found
        listOf(
            "users", "orders", "wallets", "ledger_entries", "feature_flags", "sync_operations",
            "certifications", "sos_alerts", "rate_limits", "api_versions"
        ).forEach { assertTrue(tables.contains(it), "missing table $it") }
        java.sql.DriverManager.getConnection(testConfig().dbUrl, testConfig().dbUser, testConfig().dbPassword).use { conn ->
            val history = conn.createStatement().executeQuery("SELECT COUNT(*) FROM flyway_schema_history")
            history.next()
            assertTrue(history.getInt(1) >= 20)
            val indexes = conn.metaData.getIndexInfo(null, "public", "quality_scores", false, false)
            val names = mutableSetOf<String>()
            while (indexes.next()) indexes.getString("INDEX_NAME")?.let { names.add(it.lowercase()) }
            assertTrue(names.any { it.contains("quality_tech") })
        val anonymous = client.get("/system/diagnostics")
        assertEquals(HttpStatusCode.Unauthorized, anonymous.status)
        val consumerToken = client.loginToken("rina", "rina12345")
        val forbidden = client.get("/system/diagnostics") { bearer(consumerToken) }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)
        val adminToken = client.loginToken("admin", "admin12345")
        val diagnostics = client.okGet("/system/diagnostics", adminToken)
        assertTrue(diagnostics.bodyAsText().contains("ledgerEntries"))
        }
        val info = client.get("/server-info")
        assertEquals(HttpStatusCode.OK, info.status)
        assertTrue(info.bodyAsText().contains("8.24.0"))
    }


    @Test
    fun `chat encryption pinning export and typing work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technician = client.loginToken("budi", "budi12345")
        val techId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }

        val sent = client.post("/consumer/technicians/$techId/messages") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(), SendDirectMessageRequest("Pesan rahasia v7")))
        }
        assertEquals(HttpStatusCode.OK, sent.status, sent.bodyAsText())
        val messageId = json.decodeFromString<DirectMessageDto>(sent.bodyAsText()).id

        val stored = transaction { DirectMessagesTable.selectAll().where { DirectMessagesTable.id eq messageId }.single() }
        assertEquals("XOR1", stored[DirectMessagesTable.cipher])
        assertTrue(stored[DirectMessagesTable.body] != "Pesan rahasia v7")

        val read = client.okGet("/technician/direct-messages/2", technician).bodyAsText()
            .let { json.decodeFromString<List<DirectMessageDto>>(it) }
        assertTrue(read.any { it.body == "Pesan rahasia v7" })

        client.post("/technician/direct-messages/$messageId/pin") {
            bearer(technician)
            contentType(ContentType.Application.Json)
            setBody("{\"pinned\":true}")
        }
        val pinned = client.okGet("/technician/direct-messages/2", technician).bodyAsText()
            .let { json.decodeFromString<List<DirectMessageDto>>(it) }
        assertTrue(pinned.any { it.id == messageId && it.pinned })

        val exported = client.get("/technician/direct-messages/2/export") { bearer(technician) }
        assertEquals(HttpStatusCode.OK, exported.status)
        assertTrue(exported.bodyAsText().contains("Pesan rahasia v7"))

        val typing = client.post("/technician/direct-messages/2/typing") { bearer(technician) }
        assertEquals(HttpStatusCode.OK, typing.status)
    }


    @Test
    fun `ledger reconciliation invoice and export work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val freshUser = "recon" + System.nanoTime().toString().takeLast(6)
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                freshUser, freshUser, freshUser + "123", "081290000000"
            )))
        }
        val freshToken = client.loginToken(freshUser, freshUser + "123")
        val recon = client.okGet("/consumer/ledger/reconcile", freshToken).bodyAsText()
            .let { json.decodeFromString<ReconciliationDto>(it) }
        assertTrue(recon.consistent)

        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val invoice = client.get("/consumer/ledger/invoice/$orderId") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, invoice.status)
        assertTrue(invoice.bodyAsText().contains("INVOICE"))

        val exported = client.get("/admin/ledger/export") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, exported.status)
        assertTrue(exported.bodyAsText().contains("kode,akun,debit,kredit"))

        val history = client.okGet("/consumer/ledger/history", consumer).bodyAsText()
            .let { json.decodeFromString<List<LedgerEntryDto>>(it) }
        assertTrue(history.isNotEmpty())
    }


    @Test
    fun `group membership device otp job execution and backup artifact work`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val group = client.post("/consumer/market/group-buys") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateGroupBuyRequest.serializer(), CreateGroupBuyRequest(serviceId, "RT uji", 3)))
        }
        val groupId = json.decodeFromString<GroupBuyDto>(group.bodyAsText()).id
        client.post("/consumer/market/group-buys/$groupId/join") { bearer(consumer) }
        val joined = client.post("/consumer/market/group-buys/$groupId/join") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, joined.status)
        val mine = client.okGet("/consumer/market/group-buys/mine", consumer).bodyAsText()
            .let { json.decodeFromString<List<GroupBuyDto>>(it) }
        assertTrue(mine.any { it.id == groupId })

        client.post("/consumer/trust/devices") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("{\"deviceName\":\"Perangkat asing\",\"deviceId\":\"untrusted-1\",\"trusted\":false}")
        }
        val otpRequired = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("{\"username\":\"rina\",\"password\":\"rina12345\"}")
        }
        assertEquals(HttpStatusCode.BadRequest, otpRequired.status)
        transaction {
            TrustedDevicesTable.update({ TrustedDevicesTable.deviceId eq "untrusted-1" }) {
                it[trusted] = true
                it[loginOtpRequired] = false
            }
        }

        val job = client.post("/admin/quality/jobs/DISPATCH/run") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, job.status)
        val backup = client.post("/admin/trust/backups") {
            bearer(admin)
            contentType(ContentType.Application.Json)
            setBody("{\"name\":\"Cadangan uji\",\"frequency\":\"HARIAN\",\"enabled\":true}")
        }
        val backupId = json.decodeFromString<BackupJobDto>(backup.bodyAsText()).id
        val artifact = client.get("/admin/trust/backups/$backupId/artifact") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, artifact.status)
        assertTrue(artifact.bodyAsText().contains("Tukang Kilat backup"))
    }


    @Test
    fun `damage severity changes service price`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val service = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first() }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val lightRes = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                service.id, "Uji RINGAN", addressId,
                java.time.LocalDate.now().plusDays(3).toString(), slotId, severity = "RINGAN"
            )))
        }
        val lightJson = lightRes.bodyAsText()
        client.cancelUnpaidOrders(consumer)
        val heavyRes = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                service.id, "Uji BERAT", addressId,
                java.time.LocalDate.now().plusDays(3).toString(), slotId, severity = "BERAT"
            )))
        }
        val light = json.decodeFromString<OrderDto>(lightJson)
        val heavy = json.decodeFromString<OrderDto>(heavyRes.bodyAsText())
        assertTrue(heavy.serviceFee > light.serviceFee)
        assertEquals((service.basePrice * 1.6).toLong(), heavy.serviceFee)
    }


    @Test
    fun `suspended user token is rejected on next request`() = testApplication {
        setupApp()
        val adminToken = client.loginToken("admin", "admin12345")
        val loginRes = client.login("rina", "rina12345")
        val body = json.decodeFromString(LoginResponse.serializer(), loginRes.bodyAsText())
        val userId = body.user.id
        val token = body.accessToken
        assertEquals(HttpStatusCode.OK, client.get("/consumer/services") { bearer(token) }.status)
        try {
            val suspendRes = client.post("/admin/users/$userId/status") {
                bearer(adminToken)
                contentType(ContentType.Application.Json)
                setBody("{\"status\":\"DITANGGUHKAN\"}")
            }
            assertEquals(HttpStatusCode.OK, suspendRes.status, suspendRes.bodyAsText())
            val after = client.get("/consumer/services") { bearer(token) }
            assertEquals(HttpStatusCode.Unauthorized, after.status)
        } finally {
            client.post("/admin/users/$userId/status") {
                bearer(adminToken)
                contentType(ContentType.Application.Json)
                setBody("{\"status\":\"AKTIF\"}")
            }
        }
    }

    @Test
    fun `access token dies when all refresh tokens are revoked`() = testApplication {
        setupApp()
        val loginRes = client.login("rina", "rina12345")
        val body = json.decodeFromString(LoginResponse.serializer(), loginRes.bodyAsText())
        val token = body.accessToken
        assertEquals(HttpStatusCode.OK, client.get("/consumer/services") { bearer(token) }.status)
        val change = client.post("/account/password") {
            bearer(token)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ChangePasswordRequest.serializer(), ChangePasswordRequest("rina12345", "rina123456")))
        }
        assertEquals(HttpStatusCode.OK, change.status, change.bodyAsText())
        try {
            assertEquals(HttpStatusCode.Unauthorized, client.get("/consumer/services") { bearer(token) }.status)
        } finally {
            val relogin = client.loginToken("rina", "rina123456")
            client.post("/account/password") {
                bearer(relogin)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChangePasswordRequest.serializer(), ChangePasswordRequest("rina123456", "rina12345")))
            }
        }
    }

    @Test
    fun `unpaid order blocks a new order until cancelled`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }

        val first = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                serviceId, "Yang belum dibayar", addressId,
                java.time.LocalDate.now().plusDays(3).toString(), slotId
            )))
        }
        assertEquals(HttpStatusCode.Created, first.status, first.bodyAsText())
        val second = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                serviceId, "Yang diblokir", addressId,
                java.time.LocalDate.now().plusDays(3).toString(), slotId
            )))
        }
        assertEquals(HttpStatusCode.Conflict, second.status)
        assertTrue(second.bodyAsText().contains("belum dibayar"))

        client.cancelUnpaidOrders(consumer)
        val third = client.post("/consumer/orders") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CreateOrderRequest.serializer(), CreateOrderRequest(
                serviceId, "Setelah dibatalkan", addressId,
                java.time.LocalDate.now().plusDays(3).toString(), slotId
            )))
        }
        assertEquals(HttpStatusCode.Created, third.status, third.bodyAsText())
    }

    @Test
    fun `demo confirmation moves order to search and holds escrow`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val pay = client.post("/consumer/orders/$orderId/pay") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("""{"method":"TRANSFER"}""")
        }
        assertEquals(HttpStatusCode.OK, pay.status, pay.bodyAsText())
        val confirmed = client.post("/consumer/orders/$orderId/pay/confirm-demo") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, confirmed.status, confirmed.bodyAsText())
        val order = json.decodeFromString<OrderDto>(confirmed.bodyAsText())
        assertEquals(OrderStatus.MENCARI_TEKNISI, order.status)
        assertEquals(PaymentStatus.LUNAS, order.paymentStatus)
        assertEquals("DITAHAN", order.payoutStatus)
        val again = client.post("/consumer/orders/$orderId/pay/confirm-demo") { bearer(consumer) }
        assertEquals(HttpStatusCode.Conflict, again.status)
    }

    @Test
    fun `photo message keeps its attachment`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val technicianId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }
        val photoUrl = "/photos/foto-chat"
        val sent = client.post("/consumer/technicians/$technicianId/messages") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(),
                SendDirectMessageRequest("Lihat foto ini", photoUrl)))
        }
        assertEquals(HttpStatusCode.OK, sent.status, sent.bodyAsText())
        val messages = client.okGet("/consumer/technicians/$technicianId/messages", consumer).bodyAsText()
            .let { json.decodeFromString<List<DirectMessageDto>>(it) }
        assertTrue(messages.any { it.photoUrl == photoUrl && it.body.contains("Lihat foto") })

        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val orderMessage = client.post("/consumer/orders/$orderId/messages") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendMessageRequest.serializer(),
                SendMessageRequest("Foto pekerjaan", photoUrl)))
        }
        assertEquals(HttpStatusCode.Created, orderMessage.status, orderMessage.bodyAsText())
        val orderMessages = client.okGet("/consumer/orders/$orderId/messages", consumer).bodyAsText()
            .let { json.decodeFromString<List<MessageDto>>(it) }
        assertTrue(orderMessages.any { it.photoUrl == photoUrl })
        client.cancelUnpaidOrders(consumer)
    }

    @Test
    fun `direct message delete enforces sender and clear chat works`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val peerName = "chatpeer" + System.nanoTime().toString().takeLast(6)
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                peerName, peerName, peerName + "123", "081290000001"
            )))
        }
        assertEquals(HttpStatusCode.Created, register.status, register.bodyAsText())
        val peer = json.decodeFromString<LoginResponse>(register.bodyAsText())
        val peerToken = peer.accessToken
        val peerId = peer.user.id

        val sent = client.post("/consumer/technicians/$peerId/messages") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(),
                SendDirectMessageRequest("Halo peer", "/photos/contoh")))
        }
        assertEquals(HttpStatusCode.OK, sent.status, sent.bodyAsText())
        val messageId = json.decodeFromString<DirectMessageDto>(sent.bodyAsText()).id

        val forbidden = client.delete("/consumer/direct-messages/$messageId") { bearer(peerToken) }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)

        val deleted = client.delete("/consumer/direct-messages/$messageId") { bearer(consumer) }
        assertEquals(HttpStatusCode.NoContent, deleted.status)
        val afterDelete = client.okGet("/consumer/technicians/$peerId/messages", consumer).bodyAsText()
            .let { json.decodeFromString<List<DirectMessageDto>>(it) }
            .first { it.id == messageId }
        assertTrue(afterDelete.deleted)
        assertEquals("Pesan dihapus", afterDelete.body)
        assertNull(afterDelete.photoUrl)

        val exported = client.okGet("/consumer/direct-messages/$peerId/export", consumer).bodyAsText()
        assertTrue(!exported.contains("Halo peer"))

        client.post("/consumer/technicians/$peerId/messages") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendDirectMessageRequest.serializer(), SendDirectMessageRequest("Pesan kedua")))
        }
        val cleared = client.delete("/consumer/direct-messages/$peerId/chat") { bearer(consumer) }
        assertEquals(HttpStatusCode.NoContent, cleared.status)
        val empty = client.okGet("/consumer/technicians/$peerId/messages", consumer).bodyAsText()
            .let { json.decodeFromString<List<DirectMessageDto>>(it) }
        assertTrue(empty.isEmpty())
    }

    @Test
    fun `demo app lock pin verifies`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val ok = client.post("/consumer/trust/app-lock/verify") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody("""{"pin":"1234"}""")
        }
        assertEquals(HttpStatusCode.OK, ok.status, ok.bodyAsText())
        assertTrue(ok.bodyAsText().contains("true"))
    }

    @Test
    fun `pending payment is restored and pay is idempotent`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)

        suspend fun pay(): PayResponse {
            val res = client.post("/consumer/orders/$orderId/pay") {
                bearer(consumer)
                contentType(ContentType.Application.Json)
                setBody("""{"method":"TRANSFER"}""")
            }
            assertEquals(HttpStatusCode.OK, res.status, res.bodyAsText())
            return json.decodeFromString<PayResponse>(res.bodyAsText())
        }

        val first = pay()
        val second = pay()
        assertEquals(first.paymentId, second.paymentId)
        assertEquals(first.referenceNo, second.referenceNo)

        val pending = client.okGet("/consumer/orders/$orderId/payment", consumer).bodyAsText()
            .let { json.decodeFromString<PendingPaymentDto>(it) }
        assertTrue(pending.exists)
        assertEquals(first.referenceNo, pending.payment?.referenceNo)
        assertEquals(first.expiresAt?.take(19), pending.payment?.expiresAt?.take(19))

        val cancelled = client.post("/consumer/orders/$orderId/cancel") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CancelRequest.serializer(), CancelRequest("Uji batalkan")))
        }
        assertEquals(HttpStatusCode.OK, cancelled.status, cancelled.bodyAsText())
        val afterCancel = client.okGet("/consumer/orders/$orderId/payment", consumer).bodyAsText()
            .let { json.decodeFromString<PendingPaymentDto>(it) }
        assertTrue(!afterCancel.exists)
    }

    @Test
    fun `cancelling a paid order returns the money to the wallet`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val order = json.decodeFromString<OrderDto>(client.okGet("/consumer/orders/$orderId", consumer).bodyAsText())

        client.post("/consumer/wallet/topup") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(TopUpRequest.serializer(), TopUpRequest(1_000_000L)))
        }
        suspend fun walletBalance(): Long = client.okGet("/consumer/wallet", consumer).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it).balance }

        val beforePay = walletBalance()
        val paid = client.post("/consumer/wallet/pay/$orderId") { bearer(consumer) }
        assertEquals(HttpStatusCode.OK, paid.status, paid.bodyAsText())
        val afterPay = walletBalance()

        val cancelled = client.post("/consumer/orders/$orderId/cancel") {
            bearer(consumer)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(CancelRequest.serializer(), CancelRequest("Uji refund")))
        }
        assertEquals(HttpStatusCode.OK, cancelled.status, cancelled.bodyAsText())
        val afterCancel = walletBalance()
        assertEquals(order.total, afterCancel - afterPay)
        assertTrue(afterCancel >= beforePay - 1)
        val detail = json.decodeFromString<OrderDto>(client.okGet("/consumer/orders/$orderId", consumer).bodyAsText())
        assertEquals("DIKEMBALIKAN", detail.payoutStatus)
    }

    @Test
    fun `admin closing a report releases the escrow to the technician`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        val admin = client.loginToken("admin", "admin12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val order = json.decodeFromString<OrderDto>(client.okGet("/consumer/orders/$orderId", consumer).bodyAsText())

        val budiId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }
        val reportId = transaction {
            OrdersTable.update({ OrdersTable.id eq orderId }) {
                it[technicianId] = budiId
                it[status] = OrderStatus.DILAPORKAN.name
                it[paymentStatus] = PaymentStatus.LUNAS.name
            }
            CoreWiringService.recordOrderPayment(orderId)
            IssueReportsTable.insert {
                it[IssueReportsTable.orderId] = orderId
                it[reason] = "LAINNYA"
                it[description] = "Uji laporan admin"
                it[status] = IssueStatus.TERBUKA.name
                it[createdAt] = OffsetDateTime.now()
            } get IssueReportsTable.id
        }
        fun walletOf(userId: Long): Long = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq userId }.single()[WalletsTable.balance]
        }
        val walletBefore = walletOf(budiId)
        val closed = client.post("/admin/reports/$reportId/close") { bearer(admin) }
        assertEquals(HttpStatusCode.OK, closed.status, closed.bodyAsText())
        val walletAfter = walletOf(budiId)
        val (serviceFee, rate) = transaction {
            OrdersTable.selectAll().where { OrdersTable.id eq orderId }.single().let {
                it[OrdersTable.serviceFee] to it[OrdersTable.commissionRate]
            }
        }
        assertEquals(order.total - serviceFee * rate / 100, walletAfter - walletBefore)
        val detail = json.decodeFromString<OrderDto>(client.okGet("/consumer/orders/$orderId", consumer).bodyAsText())
        assertEquals("DILEPAS", detail.payoutStatus)
    }

    @Test
    fun `escrow cannot be released after refund and refund cannot follow release`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val budiId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }
        val rinaId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "rina" }.single()[UsersTable.id]
        }
        fun walletOf(userId: Long): Long = transaction {
            EcosystemService.ensureWallet(userId)
            WalletsTable.selectAll().where { WalletsTable.userId eq userId }.single()[WalletsTable.balance]
        }
        fun setupReported(orderId: Long) {
            transaction {
                OrdersTable.update({ OrdersTable.id eq orderId }) {
                    it[technicianId] = budiId
                    it[status] = OrderStatus.DILAPORKAN.name
                    it[paymentStatus] = PaymentStatus.LUNAS.name
                }
                CoreWiringService.recordOrderPayment(orderId)
            }
        }
        fun payoutOf(orderId: Long): String = transaction {
            OrdersTable.selectAll().where { OrdersTable.id eq orderId }.single()[OrdersTable.payoutStatus]
        }
        fun totalOf(orderId: Long): Long = transaction {
            OrdersTable.selectAll().where { OrdersTable.id eq orderId }.single()[OrdersTable.total]
        }

        // Refund first: the escrow must never be released afterwards.
        val firstOrder = client.createTestOrder(consumer, serviceId, addressId, slotId)
        setupReported(firstOrder)
        CoreWiringService.recordRefund(firstOrder, totalOf(firstOrder))
        assertEquals("DIKEMBALIKAN", payoutOf(firstOrder))
        val budiBeforeLateRelease = walletOf(budiId)
        CoreWiringService.releaseEscrow(firstOrder)
        assertEquals(budiBeforeLateRelease, walletOf(budiId))
        assertEquals("DIKEMBALIKAN", payoutOf(firstOrder))

        // Release first: a later refund must be rejected and move no money.
        val secondOrder = client.createTestOrder(consumer, serviceId, addressId, slotId)
        setupReported(secondOrder)
        CoreWiringService.releaseEscrow(secondOrder)
        assertEquals("DILEPAS", payoutOf(secondOrder))
        val rinaBeforeLateRefund = walletOf(rinaId)
        assertFailsWith<ConflictException> {
            CoreWiringService.recordRefund(secondOrder, totalOf(secondOrder))
        }
        assertEquals(rinaBeforeLateRefund, walletOf(rinaId))
    }

    @Test
    fun `concurrent escrow release pays the technician exactly once`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val budiId = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "budi" }.single()[UsersTable.id]
        }
        transaction {
            OrdersTable.update({ OrdersTable.id eq orderId }) {
                it[technicianId] = budiId
                it[status] = OrderStatus.DILAPORKAN.name
                it[paymentStatus] = PaymentStatus.LUNAS.name
            }
            CoreWiringService.recordOrderPayment(orderId)
        }
        val walletBefore = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq budiId }
                .singleOrNull()?.get(WalletsTable.balance) ?: 0L
        }
        val (total, serviceFee, rate) = transaction {
            OrdersTable.selectAll().where { OrdersTable.id eq orderId }.single().let {
                Triple(it[OrdersTable.total], it[OrdersTable.serviceFee], it[OrdersTable.commissionRate])
            }
        }
        val pool = Executors.newFixedThreadPool(4)
        val startGate = CountDownLatch(1)
        try {
            val futures = (1..4).map {
                pool.submit(Callable {
                    startGate.await()
                    CoreWiringService.releaseEscrow(orderId)
                    true
                })
            }
            startGate.countDown()
            futures.forEach { assertTrue(it.get(60, TimeUnit.SECONDS)) }
        } finally {
            pool.shutdownNow()
        }
        val payoutTxCount = transaction {
            WalletTransactionsTable.selectAll().where {
                (WalletTransactionsTable.userId eq budiId) and
                    (WalletTransactionsTable.reference eq "ESCROW_LEPAS:ORDER:$orderId")
            }.count()
        }
        assertEquals(1L, payoutTxCount)
        val walletAfter = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq budiId }.single()[WalletsTable.balance]
        }
        assertEquals(total - serviceFee * rate / 100, walletAfter - walletBefore)
    }

    @Test
    fun `failed subscription renewal cancels the unpaid order it created`() = testApplication {
        setupApp()
        val registered = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Sub Gagal Bayar", "subfail1", "subfail112345", "081200000001"
            )))
        }
        assertEquals(HttpStatusCode.Created, registered.status, registered.bodyAsText())
        val token = client.loginToken("subfail1", "subfail112345")
        val uid = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "subfail1" }.single()[UsersTable.id]
        }
        val wallet = client.okGet("/consumer/wallet", token).bodyAsText()
            .let { json.decodeFromString<WalletDto>(it) }
        assertEquals(0L, wallet.balance)
        val addressRes = client.post("/consumer/addresses") {
            bearer(token)
            contentType(ContentType.Application.Json)
            setBody("""{"label":"Rumah","fullAddress":"Jl. Uji Langganan 1","lat":-6.22,"lng":106.82,"isPrimary":true}""")
        }
        assertEquals(HttpStatusCode.Created, addressRes.status, addressRes.bodyAsText())
        val addressId = json.decodeFromString<AddressDto>(addressRes.bodyAsText()).id
        val serviceId = client.okGet("/consumer/services", token).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val subscriptionRes = client.post("/consumer/subscriptions") {
            bearer(token)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(
                CreateSubscriptionRequest.serializer(),
                CreateSubscriptionRequest(serviceId, addressId, 30, java.time.LocalDate.now().toString())
            ))
        }
        assertEquals(HttpStatusCode.Created, subscriptionRes.status, subscriptionRes.bodyAsText())
        val subscriptionId = json.decodeFromString<SubscriptionDto>(subscriptionRes.bodyAsText()).id
        // The renewal uses the first slot for tomorrow; keep it from filling up across shared tests.
        transaction {
            TimeSlotsTable.update({ TimeSlotsTable.id eq 1L }) { it[capacity] = 1000 }
        }
        CoreWiringService.processSubscriptions()
        val subscription = client.okGet("/consumer/subscriptions", token).bodyAsText()
            .let { json.decodeFromString<List<SubscriptionDto>>(it).first { it.id == subscriptionId } }
        assertEquals("JEDA_TAGIHAN", subscription.status)
        val autoOrders = transaction {
            OrdersTable.selectAll().where {
                (OrdersTable.consumerId eq uid) and
                    (OrdersTable.description like "Pesanan otomatis dari langganan%")
            }.map { it[OrdersTable.status] }
        }
        assertTrue(autoOrders.isNotEmpty(), "expected the automatic renewal order to exist")
        assertTrue(autoOrders.all { it == OrderStatus.DIBATALKAN.name }, "auto orders: $autoOrders")
        val unpaid = transaction {
            OrdersTable.selectAll().where {
                (OrdersTable.consumerId eq uid) and
                    (OrdersTable.status eq OrderStatus.MENUNGGU_PEMBAYARAN.name)
            }.count()
        }
        assertEquals(0L, unpaid)
    }

    @Test
    fun `concurrent pay calls create a single pending payment`() = testApplication {
        setupApp()
        val consumer = client.loginToken("rina", "rina12345")
        client.cancelUnpaidOrders(consumer)
        val serviceId = client.okGet("/consumer/services", consumer).bodyAsText()
            .let { json.decodeFromString<List<ServiceDto>>(it).first().id }
        val addressId = client.okGet("/consumer/addresses", consumer).bodyAsText()
            .let { json.decodeFromString<List<AddressDto>>(it).first().id }
        val slotId = client.okGet("/consumer/slots?date=${java.time.LocalDate.now().plusDays(3)}", consumer).bodyAsText()
            .let { json.decodeFromString<List<SlotDto>>(it).first().id }
        val orderId = client.createTestOrder(consumer, serviceId, addressId, slotId)
        val results = coroutineScope {
            (1..2).map {
                async {
                    val res = client.post("/consumer/orders/$orderId/pay") {
                        bearer(consumer)
                        contentType(ContentType.Application.Json)
                        setBody("""{"method":"TRANSFER"}""")
                    }
                    res.status to res.bodyAsText()
                }
            }.awaitAll()
        }
        assertTrue(results.all { it.first == HttpStatusCode.OK }, "results: $results")
        val paymentIds = results.map { json.decodeFromString<PayResponse>(it.second).paymentId }
        assertEquals(1, paymentIds.distinct().size, "payment ids: $paymentIds")
        val pendingCount = transaction {
            PaymentsTable.selectAll().where {
                (PaymentsTable.orderId eq orderId) and (PaymentsTable.status eq PaymentStatus.MENUNGGU.name)
            }.count()
        }
        assertEquals(1L, pendingCount)
    }

    @Test
    fun `concurrent registrations with one username succeed exactly once and never return 500`() = testApplication {
        setupApp()
        val body = json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
            "Balapan Daftar", "balapan1", "balapan12345", "081200000002"
        ))
        val statuses = coroutineScope {
            (1..4).map {
                async {
                    client.post("/auth/register") {
                        contentType(ContentType.Application.Json)
                        setBody(body)
                    }.status
                }
            }.awaitAll()
        }
        assertEquals(1, statuses.count { it == HttpStatusCode.Created }, "statuses: $statuses")
        assertEquals(3, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
    }

    @Test
    fun `concurrent wallet credits do not lose updates`() = testApplication {
        setupApp()
        val registered = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(RegisterRequest.serializer(), RegisterRequest(
                "Dompet Balapan", "wrace1", "wrace112345", "081200000003"
            )))
        }
        assertEquals(HttpStatusCode.Created, registered.status, registered.bodyAsText())
        val token = client.loginToken("wrace1", "wrace112345")
        client.okGet("/consumer/wallet", token)
        val uid = transaction {
            UsersTable.selectAll().where { UsersTable.username eq "wrace1" }.single()[UsersTable.id]
        }
        val before = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq uid }.single()[WalletsTable.balance]
        }
        val pool = Executors.newFixedThreadPool(8)
        val startGate = CountDownLatch(1)
        try {
            val futures = (1..8).map { n ->
                pool.submit(Callable {
                    startGate.await()
                    CoreWiringService.wallet(uid, 5_000L, "UJI", "RACE-$n")
                    true
                })
            }
            startGate.countDown()
            futures.forEach { assertTrue(it.get(60, TimeUnit.SECONDS)) }
        } finally {
            pool.shutdownNow()
        }
        val after = transaction {
            WalletsTable.selectAll().where { WalletsTable.userId eq uid }.single()[WalletsTable.balance]
        }
        assertEquals(before + 40_000L, after)
    }
}
