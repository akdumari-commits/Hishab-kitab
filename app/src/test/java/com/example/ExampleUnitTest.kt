package com.example

import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testFinancialBalanceCalculations() {
        val openingBalance = 500.0
        val openingType = "GET"
        var netBalance = if (openingType == "GET") openingBalance else -openingBalance

        // 1. You gave (GAVE) 1200 to customer
        val gaveAmount = 1200.0
        netBalance += gaveAmount
        assertEquals(1700.0, netBalance, 0.001)

        // 2. Customer paid (GOT) 1000
        val gotAmount = 1000.0
        netBalance -= gotAmount
        assertEquals(700.0, netBalance, 0.001)

        // Customer still owes 700 (You will get / लेना है)
        assertTrue(netBalance > 0)
    }

    @Test
    fun testBilingualDictionaryCompleteness() {
        val essentialKeys = listOf(
            "app_name",
            "login_title",
            "gave_money",
            "got_money",
            "you_will_get",
            "you_will_give",
            "dashboard_title",
            "customers_title",
            "primary_mobile",
            "secondary_mobile",
            "alternative_mobile",
            "whatsapp_number",
            "invalid_mobile_10_digits",
            "transaction_date",
            "update_transaction",
            "verify_pin_title",
            "verify_pin_to_edit",
            "verify_pin_to_delete",
            "incorrect_pin",
            "default_pin_hint",
            "verify_continue",
            "select_number_to_call",
            "phone_label_primary",
            "phone_label_secondary",
            "phone_label_third",
            "phone_label_fourth",
            "no_phone_number",
            "reminder_title",
            "receipt_title",
            "backup_restore",
            "export_backup",
            "import_backup"
        )

        for (key in essentialKeys) {
            val en = AppStrings.get(key, AppLanguage.ENGLISH)
            val hi = AppStrings.get(key, AppLanguage.HINDI)

            assertNotNull("English key missing: $key", en)
            assertNotNull("Hindi key missing: $key", hi)
            assertNotEquals("Hindi key returned key placeholder: $key", key, hi)
            assertNotEquals("English key returned key placeholder: $key", key, en)
        }
    }

    @Test
    fun testSingleKeyFilterDeduplication() {
        val filter = com.example.util.SingleKeyFilter(cooldownMs = 300L)

        // 1. Double batch insertion: user typed '5', but streaming emulator injected "55"
        val out1 = filter.filter("", "55")
        assertEquals("5", out1)

        // 2. Triple batch insertion
        val out2 = filter.filter("10", "10999")
        assertEquals("109", out2)

        // 3. Middle cursor insertion
        val out3 = filter.filter("12", "1552")
        assertEquals("152", out3)

        // 4. Rapid duplicate event of same character within 300ms -> ignored
        val rapidDup = filter.filter("5", "55")
        assertEquals("5", rapidDup)

        // 5. Subsequent different character: user types '0' (length +1) -> instant
        val outDiff = filter.filter("5", "50")
        assertEquals("50", outDiff)

        // 6. User backspaces: length decreases
        val outBack = filter.filter("50", "5")
        assertEquals("5", outBack)
    }

    @Test
    fun testFourMobileNumbersValidationAndIndependence() {
        val utils = com.example.util.MobileValidationUtils
        val filter = com.example.util.SingleKeyFilter(cooldownMs = 120L)

        // Valid 10-digit numeric
        assertTrue(utils.isValidMobile("9876543210"))
        // Optional blank allowed when not required
        assertTrue(utils.isValidMobile(""))
        assertFalse(utils.isValidMobile("", required = true))
        // Invalid lengths or non-numeric
        assertFalse(utils.isValidMobile("98765"))
        assertFalse(utils.isValidMobile("98765432101"))
        assertFalse(utils.isValidMobile("98765abcde"))

        // Sanitizer strips non-digits and caps to 10 digits
        assertEquals("9876543210", utils.sanitizeMobileInput(filter, "", "98765-4321012"))

        // Independent storage of all 4 numbers on CustomerEntity
        val customer = com.example.data.model.CustomerEntity(
            id = "c1",
            userId = "u1",
            name = "Test Customer",
            phone = "9811111111",
            secondaryPhone = "9822222222",
            alternativePhone = "9833333333",
            whatsapp = "9844444444"
        )
        assertEquals("9811111111", customer.phone)
        assertEquals("9822222222", customer.secondaryPhone)
        assertEquals("9833333333", customer.alternativePhone)
        assertEquals("9844444444", customer.whatsapp)
    }

    @Test
    fun testTransactionDateConversionPreservesDay() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 15, 14, 30, 0)
        }
        val utcMidnight = com.example.ui.components.localMillisToUtcMidnight(cal.timeInMillis)
        val restoredLocal = com.example.ui.components.utcMidnightToLocalMillis(utcMidnight, cal.timeInMillis)
        val restoredCal = java.util.Calendar.getInstance().apply { timeInMillis = restoredLocal }

        assertEquals(2026, restoredCal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.NOVEMBER, restoredCal.get(java.util.Calendar.MONTH))
        assertEquals(15, restoredCal.get(java.util.Calendar.DAY_OF_MONTH))
    }

    @Test
    fun testMultiNumberCallSelectionCollection() {
        val utils = com.example.util.CustomerPhoneUtils

        // 1. Customer with all 4 distinct numbers collects all 4 in strict 1st -> 2nd -> 3rd -> 4th order
        val allFour = com.example.data.model.CustomerEntity(
            id = "c_all4",
            userId = "u1",
            name = "Shivam Kumar",
            phone = "9811111111",
            secondaryPhone = "9822222222",
            alternativePhone = "9833333333",
            whatsapp = "9844444444"
        )
        val allFourOptions = utils.getCallableNumbers(allFour)
        assertEquals(4, allFourOptions.size)
        assertEquals("phone_label_primary", allFourOptions[0].labelKey)
        assertEquals("9811111111", allFourOptions[0].rawNumber)
        assertEquals("98111 11111", allFourOptions[0].formattedNumber)
        assertEquals("phone_label_secondary", allFourOptions[1].labelKey)
        assertEquals("9822222222", allFourOptions[1].rawNumber)
        assertEquals("phone_label_third", allFourOptions[2].labelKey)
        assertEquals("9833333333", allFourOptions[2].rawNumber)
        assertEquals("phone_label_fourth", allFourOptions[3].labelKey)
        assertEquals("9844444444", allFourOptions[3].rawNumber)

        // 2. Customer with single number (duplicated in whatsapp) resolves to 1 direct-dial option
        val singleWithDupWa = com.example.data.model.CustomerEntity(
            id = "c_single",
            userId = "u1",
            name = "Amit Kumar",
            phone = "9811223344",
            secondaryPhone = "  ",
            alternativePhone = "",
            whatsapp = "+91 9811223344"
        )
        val singleOptions = utils.getCallableNumbers(singleWithDupWa)
        assertEquals(1, singleOptions.size)
        assertEquals("9811223344", singleOptions[0].rawNumber)
        assertEquals("phone_label_primary", singleOptions[0].labelKey)

        // 3. Customer with sparse numbers (1st and 3rd only) ignores blanks and keeps correct labels
        val sparse = com.example.data.model.CustomerEntity(
            id = "c_sparse",
            userId = "u1",
            name = "Raju Sharma",
            phone = "9876543210",
            secondaryPhone = "",
            alternativePhone = "9123456789",
            whatsapp = ""
        )
        val sparseOptions = utils.getCallableNumbers(sparse)
        assertEquals(2, sparseOptions.size)
        assertEquals(1, sparseOptions[0].slotIndex)
        assertEquals(3, sparseOptions[1].slotIndex)
        assertEquals("91234 56789", sparseOptions[1].formattedNumber)

        // 4. Customer with no numbers returns empty list
        val none = com.example.data.model.CustomerEntity(
            id = "c_none",
            userId = "u1",
            name = "Walk-in",
            phone = ""
        )
        assertTrue(utils.getCallableNumbers(none).isEmpty())
    }
}
