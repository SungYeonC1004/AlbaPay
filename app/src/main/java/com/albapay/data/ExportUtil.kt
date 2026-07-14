package com.albapay.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExportUtil {

    private val dayFormat = DateTimeFormatter.ofPattern("M/d (E)", Locale.KOREAN)

    private fun monthRecords(records: List<WorkRecord>, ym: YearMonth) =
        records.filter { YearMonth.from(it.localDate) == ym }
            .sortedWith(compareBy({ it.date }, { it.startMin }))

    // ---------- CSV ----------

    fun buildCsv(
        records: List<WorkRecord>, ym: YearMonth, wage: Int, includesJuhyu: Boolean
    ): String {
        val s = PayCalc.monthSummary(records, ym, wage, includesJuhyu)
        val sb = StringBuilder()
        sb.append('\uFEFF')  // 엑셀에서 한글이 깨지지 않도록 BOM 추가
        sb.append("날짜,시작,종료,근무시간(분),금액(원)\n")
        for (r in monthRecords(records, ym)) {
            sb.append(r.date).append(',')
                .append(PayCalc.formatTime(r.startMin)).append(',')
                .append(PayCalc.formatTime(r.endMin)).append(',')
                .append(r.workMinutes).append(',')
                .append(PayCalc.payFor(r.workMinutes, wage)).append('\n')
        }
        sb.append('\n')
        sb.append("적용 시급,").append(wage).append('\n')
        sb.append("총 근무시간,").append(PayCalc.formatDuration(s.workMinutes)).append('\n')
        sb.append("기본급,").append(s.basePay).append('\n')
        if (!includesJuhyu) sb.append("주휴수당,").append(s.juhyuPay).append('\n')
        sb.append("세전 합계,").append(s.gross).append('\n')
        sb.append("3.3% 공제 후,").append(s.net33).append('\n')
        sb.append("4대보험 공제 후,").append(s.net4).append('\n')
        return sb.toString()
    }

    // ---------- 이미지 ----------

    fun buildBitmap(
        records: List<WorkRecord>, ym: YearMonth, wage: Int, includesJuhyu: Boolean
    ): Bitmap {
        val recs = monthRecords(records, ym)
        val s = PayCalc.monthSummary(records, ym, wage, includesJuhyu)

        val width = 900
        val rowH = 52f
        val summaryLines = if (includesJuhyu) 5 else 6
        val height = (190f + recs.size * rowH + 60f + summaryLines * rowH + 60f).toInt()

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 44f; color = 0xFF2E7D32.toInt(); isFakeBoldText = true
        }
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f; color = android.graphics.Color.BLACK; isFakeBoldText = true
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f; color = android.graphics.Color.BLACK
        }
        val gray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 26f; color = 0xFF777777.toInt()
        }
        val right = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f; color = android.graphics.Color.BLACK
            textAlign = Paint.Align.RIGHT
        }
        val rightBold = Paint(right).apply { isFakeBoldText = true }
        val line = Paint().apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 2f }

        var y = 70f
        c.drawText("${ym.year}년 ${ym.monthValue}월 알바 기록", 40f, y, title)
        y += 44f
        c.drawText("시급 ${PayCalc.formatWon(wage.toLong())}", 40f, y, gray)
        y += 44f

        c.drawText("날짜", 40f, y, bold)
        c.drawText("시간", 250f, y, bold)
        c.drawText("근무", 520f, y, bold)
        c.drawText("금액", 860f, y, rightBold)
        y += 14f
        c.drawLine(40f, y, width - 40f, y, line)
        y += 40f

        for (r in recs) {
            c.drawText(r.localDate.format(dayFormat), 40f, y, text)
            c.drawText("${PayCalc.formatTime(r.startMin)} ~ ${PayCalc.formatTime(r.endMin)}", 250f, y, text)
            c.drawText(PayCalc.formatDuration(r.workMinutes), 520f, y, text)
            c.drawText(PayCalc.formatWon(PayCalc.payFor(r.workMinutes, wage)), 860f, y, right)
            y += rowH
        }
        if (recs.isEmpty()) {
            c.drawText("기록 없음", 40f, y, gray)
            y += rowH
        }

        y += 6f
        c.drawLine(40f, y, width - 40f, y, line)
        y += 46f

        fun summaryRow(label: String, value: String, boldRow: Boolean = false) {
            c.drawText(label, 40f, y, if (boldRow) bold else text)
            c.drawText(value, 860f, y, if (boldRow) rightBold else right)
            y += rowH
        }
        summaryRow("총 근무시간", PayCalc.formatDuration(s.workMinutes), boldRow = true)
        summaryRow("기본급", PayCalc.formatWon(s.basePay))
        if (!includesJuhyu) summaryRow("주휴수당", PayCalc.formatWon(s.juhyuPay))
        summaryRow("세전 합계", PayCalc.formatWon(s.gross), boldRow = true)
        summaryRow("3.3% 공제 후", PayCalc.formatWon(s.net33))
        summaryRow("4대보험 공제 후", PayCalc.formatWon(s.net4))

        return bmp
    }

    // ---------- 저장 / 공유 ----------

    fun exportImage(
        context: Context, records: List<WorkRecord>, ym: YearMonth, wage: Int, includesJuhyu: Boolean
    ) {
        val bmp = buildBitmap(records, ym, wage, includesJuhyu)
        val bytes = ByteArrayOutputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            it.toByteArray()
        }
        val name = "알바기록_${ym.year}년${ym.monthValue}월.png"
        val saved = saveToMediaStore(context, name, bytes, "image/png", isImage = true)
        Toast.makeText(
            context,
            if (saved) "갤러리(Pictures/알바페이)에 저장했어요" else "공유로 저장해 주세요",
            Toast.LENGTH_SHORT
        ).show()
        share(context, name, bytes, "image/png")
    }

    fun exportCsv(
        context: Context, records: List<WorkRecord>, ym: YearMonth, wage: Int, includesJuhyu: Boolean
    ) {
        val bytes = buildCsv(records, ym, wage, includesJuhyu).toByteArray(Charsets.UTF_8)
        val name = "알바기록_${ym.year}년${ym.monthValue}월.csv"
        val saved = saveToMediaStore(context, name, bytes, "text/csv", isImage = false)
        Toast.makeText(
            context,
            if (saved) "다운로드(Download/알바페이)에 저장했어요" else "공유로 저장해 주세요",
            Toast.LENGTH_SHORT
        ).show()
        share(context, name, bytes, "text/csv")
    }

    private fun saveToMediaStore(
        context: Context, fileName: String, bytes: ByteArray, mime: String, isImage: Boolean
    ): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false  // 구버전은 공유 시트로 저장
        return try {
            val collection =
                if (isImage) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (isImage) "Pictures/알바페이" else "Download/알바페이"
                )
            }
            val uri = context.contentResolver.insert(collection, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun share(context: Context, fileName: String, bytes: ByteArray, mime: String) {
        val dir = File(context.cacheDir, "export").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "com.albapay.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "내보내기"))
    }
}
