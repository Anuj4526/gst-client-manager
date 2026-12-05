package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ClientStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromString(value: String): ClientStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.label.equals(value, ignoreCase = true) }
                ?: ACTIVE
    }
}

enum class ReturnType(val code: String, val displayName: String) {
    GSTR_1("GSTR-1", "GSTR-1"),
    GSTR_3B("GSTR-3B", "GSTR-3B");

    companion object {
        fun fromString(value: String): ReturnType =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.code.equals(value, ignoreCase = true)
            } ?: GSTR_1
    }
}

enum class FilingStatus(val label: String) {
    FILED("Filed"),
    PENDING("Pending"),
    NOT_APPLICABLE("Not Applicable");

    companion object {
        fun fromString(value: String): FilingStatus =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.label.equals(value, ignoreCase = true)
            } ?: PENDING
    }
}

data class FiscalMonth(
    val index: Int,
    val shortName: String,
    val fullName: String,
    val calendarMonth: Int,
    val isSecondCalendarYear: Boolean
)

object FinancialYearHelper {

    val availableFinancialYears: List<String> = listOf(
        "2026-27",
        "2025-26",
        "2024-25",
        "2023-24",
        "2022-23",
        "2021-22",
        "2020-21",
        "2019-20",
        "2018-19",
        "2017-18"
    )

    val fiscalMonths: List<FiscalMonth> = listOf(
        FiscalMonth(0, "Apr", "April", 4, false),
        FiscalMonth(1, "May", "May", 5, false),
        FiscalMonth(2, "Jun", "June", 6, false),
        FiscalMonth(3, "Jul", "July", 7, false),
        FiscalMonth(4, "Aug", "August", 8, false),
        FiscalMonth(5, "Sep", "September", 9, false),
        FiscalMonth(6, "Oct", "October", 10, false),
        FiscalMonth(7, "Nov", "November", 11, false),
        FiscalMonth(8, "Dec", "December", 12, false),
        FiscalMonth(9, "Jan", "January", 1, true),
        FiscalMonth(10, "Feb", "February", 2, true),
        FiscalMonth(11, "Mar", "March", 3, true)
    )

    fun startYearOf(financialYear: String): Int {
        return financialYear.substringBefore("-").toIntOrNull() ?: 2026
    }

    fun calendarYearFor(financialYear: String, monthIndex: Int): Int {
        val startYear = startYearOf(financialYear)
        val month = fiscalMonths.getOrElse(monthIndex) { fiscalMonths.first() }
        return if (month.isSecondCalendarYear) startYear + 1 else startYear
    }

    fun taxPeriodLabel(financialYear: String, monthIndex: Int): String {
        val month = fiscalMonths.getOrElse(monthIndex) { fiscalMonths.first() }
        val year = calendarYearFor(financialYear, monthIndex)
        return "${month.fullName} $year"
    }

    fun monthName(monthIndex: Int): String {
        return fiscalMonths.getOrElse(monthIndex) { fiscalMonths.first() }.fullName
    }

    fun currentFinancialYear(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val monthZeroBased = cal.get(Calendar.MONTH) // 0=Jan .. 3=Apr
        val startYear = if (monthZeroBased >= Calendar.APRIL) year else year - 1
        val endYearShort = (startYear + 1) % 100
        val fy = String.format(Locale.US, "%d-%02d", startYear, endYearShort)
        return if (fy in availableFinancialYears) fy else availableFinancialYears.first()
    }

    fun currentFiscalMonthIndex(): Int {
        val cal = Calendar.getInstance()
        val monthOneBased = cal.get(Calendar.MONTH) + 1
        return fiscalMonths.firstOrNull { it.calendarMonth == monthOneBased }?.index ?: 0
    }

    fun previousMonthsIndicesFor(financialYear: String): List<Int> {
        val currentFy = currentFinancialYear()
        return if (financialYear == currentFy) {
            val currentIdx = currentFiscalMonthIndex()
            if (currentIdx > 0) (0 until currentIdx).toList() else listOf(0)
        } else {
            (0..11).toList()
        }
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDisplayDate(isoDate: String): String {
        if (isoDate.isBlank()) return "Not Filed"
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = parser.parse(isoDate)
            if (parsed != null) {
                SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(parsed)
            } else {
                isoDate
            }
        } catch (_: Exception) {
            isoDate
        }
    }

}

enum class PortalType(
    val label: String,
    val shortLabel: String,
    val loginUrl: String,
    val allowedHost: String
) {
    GST_PORTAL(
        label = "GST Portal",
        shortLabel = "GST",
        loginUrl = "https://services.gst.gov.in/services/login",
        allowedHost = "services.gst.gov.in"
    ),
    EWAY_BILL(
        label = "E-Way Bill Portal",
        shortLabel = "E-Way Bill",
        loginUrl = "https://ewaybillgst.gov.in/login.aspx",
        allowedHost = "ewaybillgst.gov.in"
    );

    companion object {
        fun fromString(value: String?): PortalType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GST_PORTAL
    }
}

data class ClientModel(
    val id: String = "",
    val clientName: String,
    val tradeName: String,
    val status: ClientStatus = ClientStatus.ACTIVE,
    val gstUsername: String = "",
    val gstPassword: String = "",
    val ewayBillId: String = "",
    val ewayBillPassword: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class GstReturnRecord(
    val id: String = "",
    val clientId: String,
    val financialYear: String,
    val monthIndex: Int,
    val returnType: ReturnType,
    val filingStatus: FilingStatus = FilingStatus.PENDING,
    val actualFilingDate: String = "",
    val taxPeriod: String = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex),
    val remarks: String = "",
    val isLocked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class NoteModel(
    val id: String = "",
    val title: String,
    val description: String,
    val clientId: String? = null,
    val linkedClientName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class DashboardMetrics(
    val totalClients: Int = 0,
    val activeClients: Int = 0,
    val inactiveClients: Int = 0,
    val gstr1Filed: Int = 0,
    val gstr1Pending: Int = 0,
    val gstr3bFiled: Int = 0,
    val gstr3bPending: Int = 0,
    val recentClients: List<ClientModel> = emptyList()
)

data class ExportRow(
    val clientName: String,
    val tradeName: String,
    val clientStatus: String,
    val financialYear: String,
    val month: String,
    val returnType: String,
    val filingStatus: String,
    val actualFilingDate: String,
    val taxPeriod: String,
    val remarks: String
)
