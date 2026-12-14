package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class SessionRole(val label: String) {
    USER("User (Pelaksana)"),
    ADMIN("Admin"),
    GUEST("Tamu (Guest)");

    companion object {
        fun fromRaw(raw: String?): SessionRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class ProjectStatus(val label: String) {
    AKTIF("Aktif"),
    SELESAI("Selesai"),
    DITUNDA("Ditunda");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: AKTIF
    }
}

enum class SpkStatus(val label: String) {
    DRAFT("Draft"),
    AKTIF("Aktif"),
    SELESAI("Selesai");

    companion object {
        fun fromRaw(raw: String?): SpkStatus =
            entries.firstOrNull { it.name == raw } ?: AKTIF
    }
}

enum class WorkerRole(val label: String) {
    PENANGGUNG_JAWAB("Penanggung Jawab"),
    MANDOR("Mandor"),
    PEKERJA("Pekerja");

    companion object {
        fun fromRaw(raw: String?): WorkerRole =
            entries.firstOrNull { it.name == raw } ?: PEKERJA
    }
}

enum class WorkerStatus(val label: String) {
    TUKANG("Tukang"),
    KENEK("Kenek"),
    MANDOR("Mandor"),
    PENANGGUNG_JAWAB("Penanggung Jawab");

    companion object {
        fun fromRaw(raw: String?): WorkerStatus =
            entries.firstOrNull { it.name == raw } ?: TUKANG
    }
}

enum class WorkerActiveStatus(val label: String) {
    AKTIF("Aktif"),
    LIBUR("Libur"),
    SELESAI("Selesai");

    companion object {
        fun fromRaw(raw: String?): WorkerActiveStatus =
            entries.firstOrNull { it.name == raw } ?: AKTIF
    }
}

enum class BillingStatus(val label: String) {
    DRAFT("Draft"),
    DIAJUKAN("Diajukan"),
    VERIFIKASI("Verifikasi"),
    DISETUJUI("Disetujui"),
    DIBAYAR("Dibayar"),
    DITOLAK("Ditolak");

    companion object {
        fun fromRaw(raw: String?): BillingStatus =
            entries.firstOrNull { it.name == raw } ?: DIAJUKAN
    }
}

enum class ShopdrawingFileType(val label: String) {
    PDF("PDF"),
    JPG("JPG");

    companion object {
        fun fromRaw(raw: String?): ShopdrawingFileType =
            entries.firstOrNull { it.name == raw } ?: JPG
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredMode: String = SessionRole.USER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val name: String = "",
    val location: String = "",
    val clientName: String = "",
    val picName: String = "",
    val description: String = "",
    val publicProject: Boolean = true,
    val status: String = ProjectStatus.AKTIF.name,
    val overallProgressPercent: Double = 0.0,
    val previousWeekPercent: Double = 0.0,
    val currentWeekPercent: Double = 0.0,
    val latestThursdayCutoff: String = ThursdayCalendarUtils.currentThursdayKey(),
    val latestBillingStatus: String = "BELUM ADA",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpkDocument(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val spkNumber: String = "",
    val title: String = "",
    val contractorName: String = "",
    val scopeOfWork: String = "",
    val contractValue: Long = 0L,
    val startDate: String = "",
    val endDate: String = "",
    val status: String = SpkStatus.AKTIF.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectWorker(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val name: String = "",
    val role: String = WorkerRole.PEKERJA.name,
    val workerStatus: String = WorkerStatus.TUKANG.name,
    val workArea: String = "",
    val activeStatus: String = WorkerActiveStatus.AKTIF.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OknamItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val groupName: String = "",
    val itemName: String = "",
    val unit: String = "m2",
    val targetVolume: Double = 1.0,
    val previousWeekVolume: Double = 0.0,
    val currentWeekVolume: Double = 0.0,
    val unitPrice: Long = 0L,
    val weightPercent: Double = 0.0,
    val thursdayCutoffKey: String = ThursdayCalendarUtils.currentThursdayKey(),
    val monthKey: String = ThursdayCalendarUtils.currentMonthKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val cumulativeVolume: Double
        get() = (previousWeekVolume + currentWeekVolume).coerceAtLeast(0.0)

    val previousPercent: Double
        get() = if (targetVolume > 0.0) ((previousWeekVolume / targetVolume) * 100.0).coerceIn(0.0, 100.0) else 0.0

    val currentWeekPercent: Double
        get() = if (targetVolume > 0.0) ((currentWeekVolume / targetVolume) * 100.0).coerceIn(0.0, 100.0) else 0.0

    val cumulativePercent: Double
        get() = if (targetVolume > 0.0) ((cumulativeVolume / targetVolume) * 100.0).coerceIn(0.0, 100.0) else 0.0
}

@Keep
@IgnoreExtraProperties
data class WeeklyRecap(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val thursdayDate: String = ThursdayCalendarUtils.currentThursdayKey(),
    val weekLabel: String = ThursdayCalendarUtils.formatThursdayLabel(ThursdayCalendarUtils.currentThursdayDate()),
    val monthKey: String = ThursdayCalendarUtils.currentMonthKey(),
    val previousWeekPercent: Double = 0.0,
    val currentWeekPercent: Double = 0.0,
    val cumulativePercent: Double = 0.0,
    val totalItemsCount: Long = 0L,
    val totalOpnameValue: Long = 0L,
    val closed: Boolean = false,
    val groupSummaryText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyRecap(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val monthKey: String = ThursdayCalendarUtils.currentMonthKey(),
    val monthLabel: String = ThursdayCalendarUtils.formatMonthLabel(ThursdayCalendarUtils.currentThursdayDate()),
    val monthlyDeltaPercent: Double = 0.0,
    val cumulativePercent: Double = 0.0,
    val thursdayClosingCount: Long = 0L,
    val totalOpnameValue: Long = 0L,
    val groupSummaryText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillingSubmission(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val billingNumber: String = "",
    val termName: String = "",
    val progressPercent: Double = 0.0,
    val amount: Long = 0L,
    val submittedDate: String = "",
    val status: String = BillingStatus.DIAJUKAN.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DrawingPoint(
    val x: Double = 0.0,
    val y: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class DrawingStroke(
    val colorHex: Long = 0xFFFFEE58L,
    val widthDp: Double = 18.0,
    val isHighlighter: Boolean = true,
    val pageIndex: Int = 0,
    val points: List<DrawingPoint> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class DrawingTextAnnotation(
    val id: String = "",
    val text: String = "",
    val x: Double = 0.5,
    val y: Double = 0.5,
    val colorHex: Long = 0xFFDC2626L,
    val fontSizeSp: Double = 14.0,
    val pageIndex: Int = 0
)

@Keep
@IgnoreExtraProperties
data class Shopdrawing(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val publicProject: Boolean = true,
    val title: String = "",
    val fileName: String = "",
    val fileType: String = ShopdrawingFileType.JPG.name,
    val localFileUri: String = "",
    val pageCount: Int = 1,
    val strokes: List<Map<String, Any>> = emptyList(),
    val textAnnotations: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStrokes(): List<DrawingStroke> = strokes.mapNotNull { map ->
        val rawPoints = map["points"] as? List<*> ?: return@mapNotNull null
        val points = rawPoints.mapNotNull { pt ->
            val pMap = pt as? Map<*, *> ?: return@mapNotNull null
            val px = (pMap["x"] as? Number)?.toDouble() ?: return@mapNotNull null
            val py = (pMap["y"] as? Number)?.toDouble() ?: return@mapNotNull null
            DrawingPoint(px, py)
        }
        if (points.isEmpty()) return@mapNotNull null
        DrawingStroke(
            colorHex = (map["colorHex"] as? Number)?.toLong() ?: 0xFFFFEE58L,
            widthDp = (map["widthDp"] as? Number)?.toDouble() ?: 18.0,
            isHighlighter = map["isHighlighter"] as? Boolean ?: true,
            pageIndex = (map["pageIndex"] as? Number)?.toInt() ?: 0,
            points = points
        )
    }

    fun parsedTextAnnotations(): List<DrawingTextAnnotation> = textAnnotations.mapNotNull { map ->
        val text = map["text"] as? String ?: return@mapNotNull null
        DrawingTextAnnotation(
            id = map["id"] as? String ?: "",
            text = text,
            x = (map["x"] as? Number)?.toDouble() ?: 0.5,
            y = (map["y"] as? Number)?.toDouble() ?: 0.5,
            colorHex = (map["colorHex"] as? Number)?.toLong() ?: 0xFFDC2626L,
            fontSizeSp = (map["fontSizeSp"] as? Number)?.toDouble() ?: 14.0,
            pageIndex = (map["pageIndex"] as? Number)?.toInt() ?: 0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class GuestComment(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val projectOwnerId: String = "",
    val publicProject: Boolean = true,
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "TAMU",
    val message: String = "",
    val readByOwner: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object ThursdayCalendarUtils {
    private val indonesianLocale = Locale("id", "ID")
    private val keyFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthKeyFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    private val thursdayLabelFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", indonesianLocale)
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", indonesianLocale)

    fun currentThursdayDate(today: LocalDate = LocalDate.now()): LocalDate =
        today.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))

    fun nextThursdayDate(currentCutoffKey: String): LocalDate {
        val current = runCatching { LocalDate.parse(currentCutoffKey, keyFormatter) }
            .getOrElse { currentThursdayDate() }
        return current.plusWeeks(1)
    }

    fun currentThursdayKey(today: LocalDate = LocalDate.now()): String =
        currentThursdayDate(today).format(keyFormatter)

    fun currentMonthKey(today: LocalDate = LocalDate.now()): String =
        currentThursdayDate(today).format(monthKeyFormatter)

    fun isTodayThursday(today: LocalDate = LocalDate.now()): Boolean =
        today.dayOfWeek == DayOfWeek.THURSDAY

    fun formatThursdayLabel(date: LocalDate): String =
        date.format(thursdayLabelFormatter).replaceFirstChar { it.uppercase() }

    fun formatThursdayLabelFromKey(key: String): String {
        val date = runCatching { LocalDate.parse(key, keyFormatter) }.getOrNull() ?: return key
        return formatThursdayLabel(date)
    }

    fun formatMonthLabel(date: LocalDate): String =
        date.format(monthLabelFormatter).replaceFirstChar { it.uppercase() }

    fun formatMonthLabelFromKey(monthKey: String): String {
        val date = runCatching { LocalDate.parse("$monthKey-01", keyFormatter) }.getOrNull() ?: return monthKey
        return formatMonthLabel(date)
    }

    fun todayIso(): String = LocalDate.now().format(keyFormatter)
}

object FormatUtils {
    private val rupiahFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale("id", "ID")).apply {
        maximumFractionDigits = 0
    }

    fun formatRupiah(amount: Long): String = rupiahFormat.format(amount)

    fun formatPercent(value: Double): String = String.format(Locale.US, "%.1f%%", value.coerceIn(0.0, 100.0))

    fun formatVolume(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
}
