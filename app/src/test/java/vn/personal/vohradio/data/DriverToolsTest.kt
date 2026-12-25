package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverToolsTest {

    @Test
    fun vehicleCareEvaluator_detectsDueAndOverdueCorrectly() {
        val info = VehicleCareInfo(
            plateLabel = "XL7",
            inspectionDate = "2026-12-30",
            insuranceDate = "2026-12-20",
            oilServiceDate = "2027-03-01",
            warnDaysBefore = 15
        )
        val due = VehicleCareEvaluator.findDueItems(info, todayDateStr = "2026-12-25")
        assertEquals(2, due.size)
        assertEquals("Bảo hiểm TNDS", due[0].labelVi)
        assertEquals(-5, due[0].daysRemaining)
        assertEquals("Đăng kiểm", due[1].labelVi)
        assertEquals(5, due[1].daysRemaining)

        val summaryVi = VehicleCareEvaluator.buildReminderSummary(info, due, english = false)
        assertTrue(summaryVi.contains("XL7"))
        assertTrue(summaryVi.contains("quá hạn 5 ngày"))
        assertTrue(summaryVi.contains("còn 5 ngày"))
        assertEquals("30/12/2026", VehicleCareEvaluator.formatDisplayDate("2026-12-30"))
    }

    @Test
    fun emergencyCatalog_hasValidOfficialNumbersAndSanitizer() {
        val phones = DriverEmergencyCatalog.officialContacts.map { it.phone }
        assertTrue(phones.contains("113"))
        assertTrue(phones.contains("114"))
        assertTrue(phones.contains("115"))
        assertTrue(phones.contains("19008099"))
        assertTrue(phones.contains("19006010"))
        assertTrue(phones.contains("19009080"))
        assertEquals(6, phones.size)
        assertEquals("02862529191", DriverEmergencyCatalog.sanitizePhoneForDial("028 6252-9191"))
        assertEquals("hcm", DriverEmergencyCatalog.findCity("unknown").key)
    }

    @Test
    fun mapsHelper_extractsCoordinatesLinksAndAddresses() {
        assertEquals(
            "10.8231,106.6297",
            DriverMapsHelper.extractDestinationQuery("https://www.google.com/maps/@10.8231,106.6297,15z")
        )
        assertEquals(
            "10.8231,106.6297",
            DriverMapsHelper.extractDestinationQuery("10.8231, 106.6297")
        )
        assertEquals(
            "12 Nguyen Van Bao",
            DriverMapsHelper.extractDestinationQuery("https://maps.google.com/?q=12+Nguyen+Van+Bao")
        )
        val uri = DriverMapsHelper.buildNavigationUri("12 Nguyễn Văn Bảo")
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("google.navigation:q="))
        val share = DriverMapsHelper.buildCoordinateShareText(10.8231, 106.6297, english = false)
        assertTrue(share.contains("https://maps.google.com/?q=10.823100,106.629700"))
    }

    @Test
    fun morningWeatherService_parsesOpenMeteoJsonAccurately() {
        val sampleJson = """
            {
              "current": { "temperature_2m": 29.4, "weather_code": 61 },
              "daily": {
                "temperature_2m_max": [33.6],
                "temperature_2m_min": [24.2],
                "precipitation_probability_max": [70]
              }
            }
        """.trimIndent()
        val report = MorningWeatherService.parseOpenMeteoJson(sampleJson, "TP.HCM")
        assertNotNull(report)
        assertEquals(29, report!!.currentTempC)
        assertEquals(34, report.maxTempC)
        assertEquals(24, report.minTempC)
        assertEquals(70, report.rainChancePct)
        assertTrue(report.spokenVi.contains("TP.HCM"))
        assertTrue(report.spokenVi.contains("70 phần trăm"))
    }

    @Test
    fun roadSpeedEstimator_prefersExplicitMaxspeedAndFlagsClassDefaults() {
        val explicitJson = """
            {
              "elements": [
                { "tags": { "highway": "primary", "name": "QL1A" } },
                { "tags": { "highway": "trunk", "maxspeed": "80;60", "name": "Xa lo Ha Noi" } }
              ]
            }
        """.trimIndent()
        val est1 = RoadSpeedEstimator.parseOverpassResponse(explicitJson)
        assertNotNull(est1)
        assertEquals(80, est1!!.limitKmh)
        assertFalse(est1.isEstimatedByClass)

        val fallbackJson = """
            {
              "elements": [
                { "tags": { "highway": "motorway", "name": "Cao toc Long Thanh" } }
              ]
            }
        """.trimIndent()
        val est2 = RoadSpeedEstimator.parseOverpassResponse(fallbackJson)
        assertNotNull(est2)
        assertEquals(100, est2!!.limitKmh)
        assertTrue(est2.isEstimatedByClass)
    }
}
