package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.LabAlert
import com.example.data.LabFormatters
import com.example.data.LabOrder
import java.io.FileOutputStream

object ServiceNotePrinter {

    fun buildNoteText(labName: String, order: LabOrder): String = buildString {
        appendLine("==============================")
        appendLine(labName.uppercase())
        appendLine("NOTA DE SERVIÇO · FICHA ${order.fichaCode}")
        appendLine("==============================")
        appendLine("Cliente: ${order.clientName}")
        appendLine("Paciente: ${order.patientName}")
        appendLine("Serviço: ${order.serviceType}")
        if (order.toothShade.isNotBlank()) appendLine("Cor / Escala: ${order.toothShade}")
        appendLine("Etapa: ${order.stageEnum.label}")
        appendLine("Situação: ${order.statusEnum.label}")
        if (order.collaboratorName.isNotBlank()) appendLine("Responsável: ${order.collaboratorName}")
        val timePart = if (order.dueTime.isNotBlank()) " às ${order.dueTime}" else ""
        appendLine("Entrega: ${LabFormatters.isoToDisplayDate(order.dueDateIso)}$timePart")
        appendLine("Valor: ${LabFormatters.formatCurrency(order.valueCents)}")
        appendLine("Pagamento: ${if (order.paid) "Recebido" else "A Receber"}")
        if (order.notes.isNotBlank()) {
            appendLine()
            appendLine("Observações:")
            appendLine(order.notes)
        }
        appendLine("------------------------------")
        appendLine("Emitido em ${LabFormatters.isoToDisplayDate(LabFormatters.todayIso())}")
    }

    fun shareServiceNote(context: Context, labName: String, order: LabOrder) {
        val text = buildNoteText(labName, order)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Nota de Serviço - Ficha ${order.fichaCode}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar Nota de Serviço"))
    }

    fun shareAlertsSummaryByEmail(context: Context, labName: String, alerts: List<LabAlert>) {
        val body = buildString {
            appendLine("Resumo de Alertas — $labName")
            appendLine("Data: ${LabFormatters.isoToDisplayDate(LabFormatters.todayIso())}")
            appendLine()
            if (alerts.isEmpty()) {
                appendLine("Tudo em dia! Nenhum alerta pendente.")
            } else {
                alerts.forEachIndexed { idx, alert ->
                    appendLine("${idx + 1}. ${alert.title}")
                    appendLine("   ${alert.subtitle}")
                }
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_SUBJECT, "Alertas $labName - ${LabFormatters.isoToDisplayDate(LabFormatters.todayIso())}")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Enviar alertas por e-mail"))
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Alertas $labName")
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(fallback, "Compartilhar alertas"))
        }
    }

    fun printServiceNote(context: Context, labName: String, order: LabOrder) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Nota_${order.fichaCode}"
        printManager.print(jobName, ServiceNotePrintAdapter(labName, order), PrintAttributes.Builder().build())
    }

    private class ServiceNotePrintAdapter(
        private val labName: String,
        private val order: LabOrder,
    ) : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("nota_${order.fichaCode}.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val pdf = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
                val page = pdf.startPage(pageInfo)
                drawNoteOnCanvas(page.canvas, labName, order)
                pdf.finishPage(page)
                FileOutputStream(destination.fileDescriptor).use { out -> pdf.writeTo(out) }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Falha ao gerar PDF")
            } finally {
                pdf.close()
            }
        }

        private fun drawNoteOnCanvas(canvas: Canvas, labName: String, order: LabOrder) {
            val blue = Color.rgb(26, 115, 232)
            val darkText = Color.rgb(19, 34, 56)
            val mutedText = Color.rgb(93, 111, 134)
            val lightBg = Color.rgb(244, 247, 251)
            val borderColor = Color.rgb(226, 233, 242)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = blue }
            canvas.drawRoundRect(RectF(40f, 40f, 555f, 128f), 14f, 14f, headerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(labName, 64f, 82f, titlePaint)

            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 255, 255, 255)
                textSize = 13f
            }
            canvas.drawText("NOTA DE SERVIÇO / EXPEDIÇÃO", 64f, 106f, subtitlePaint)

            val fichaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Ficha ${order.fichaCode}", 531f, 86f, fichaPaint)

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lightBg }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            canvas.drawRoundRect(RectF(40f, 152f, 555f, 460f), 12f, 12f, cardPaint)
            canvas.drawRoundRect(RectF(40f, 152f, 555f, 460f), 12f, 12f, strokePaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 14f
            }

            var y = 188f
            fun drawRow(label: String, value: String) {
                canvas.drawText(label.uppercase(), 64f, y, labelPaint)
                canvas.drawText(value.ifBlank { "—" }, 64f, y + 18f, valuePaint)
                y += 46f
            }

            drawRow("Cliente / Consultório", order.clientName)
            drawRow("Paciente", order.patientName)
            drawRow("Serviço Protético", order.serviceType)
            drawRow("Cor / Escala Dental", order.toothShade)
            drawRow("Etapa Atual · Situação", "${order.stageEnum.label} · ${order.statusEnum.label}")
            val timePart = if (order.dueTime.isNotBlank()) " às ${order.dueTime}" else ""
            drawRow("Data de Entrega", "${LabFormatters.isoToDisplayDate(order.dueDateIso)}$timePart")

            val rightX = 330f
            canvas.drawText("RESPONSÁVEL", rightX, 188f, labelPaint)
            canvas.drawText(order.collaboratorName.ifBlank { "Bancada Principal" }, rightX, 206f, valuePaint)

            canvas.drawText("VALOR DO SERVIÇO", rightX, 234f, labelPaint)
            val moneyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blue
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(LabFormatters.formatCurrency(order.valueCents), rightX, 260f, moneyPaint)

            canvas.drawText("PAGAMENTO", rightX, 286f, labelPaint)
            val payPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (order.paid) Color.rgb(22, 163, 74) else Color.rgb(217, 119, 6)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(if (order.paid) "Recebido" else "A Receber", rightX, 305f, payPaint)

            if (order.notes.isNotBlank()) {
                canvas.drawText("OBSERVAÇÕES TÉCNICAS", 64f, 496f, labelPaint)
                canvas.drawRoundRect(RectF(40f, 508f, 555f, 588f), 10f, 10f, strokePaint)
                canvas.drawText(order.notes.take(90), 58f, 538f, valuePaint)
                if (order.notes.length > 90) {
                    canvas.drawText(order.notes.drop(90).take(90), 58f, 560f, valuePaint)
                }
            }

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                strokeWidth = 1f
            }
            canvas.drawLine(64f, 700f, 250f, 700f, linePaint)
            canvas.drawText("Assinatura do Laboratório", 64f, 718f, labelPaint)
            canvas.drawLine(345f, 700f, 531f, 700f, linePaint)
            canvas.drawText("Recebido por / Data", 345f, 718f, labelPaint)

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 10f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "Documento emitido em ${LabFormatters.isoToDisplayDate(LabFormatters.todayIso())} · $labName",
                297.5f,
                796f,
                footerPaint,
            )
        }
    }
}
