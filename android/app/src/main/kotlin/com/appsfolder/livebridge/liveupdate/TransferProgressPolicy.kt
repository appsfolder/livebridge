package com.appsfolder.livebridge.liveupdate

import java.util.Locale

internal object TransferProgressPolicy {
    enum class TransferDirection {
        UPLOAD,
        DOWNLOAD,
        NONE
    }

    private val uploadDirectionPattern = Regex(
        """(?:\b(?:upload(?:ing|ed|s)?|sending|sent|backing\s*up|backup|cloud\s*backup|syncing\s+up|exporting|publishing|pushing|submitting)\b|업로드|전송\s*중|백업|отправк\p{L}*|загрузк\p{L}*\s+на|резервн\p{L}*|上传|上傳|发送|發送|备份|備份|subiendo|enviando|caricamento|hochladen|senden|yükleniyor|gönderiliyor)""",
        RegexOption.IGNORE_CASE
    )

    private val downloadDirectionPattern = Regex(
        """(?:\b(?:download(?:ing|ed|s)?|saving|saved|fetching|retrieving|receiving|pulling|importing)\b|다운로드|내려받\p{L}*|저장\s*중|скачиван\p{L}*|загрузк\p{L}*|下载|下載|保存|descargando|guardando|scaricamento|salvataggio|herunterladen|speichern|baixando|indiriliyor)""",
        RegexOption.IGNORE_CASE
    )

    private val activeTransferOrUpdatePattern = Regex(
        """(?:\b(?:downloading|uploading|sending|saving|fetching|updating|installing|firmware\s+update|software\s+update|system\s+update|backing\s*up|backup|transferring|syncing|migrating|restoring)\b|다운로드|업로드|업데이트|설치|скачиван|обновлен|установк|下载|上传|更新|安装)""",
        RegexOption.IGNORE_CASE
    )

    private val batteryOrAccessoryPattern = Regex(
        """(?:\b(?:battery|bat\.|batt|charging|charged|charge\s+level|power\s+level|power\s+bank|buds\w*|earbuds?|airpods?|headphones?|headset|smartwatch|galaxy\s+watch\w*|apple\s+watch|watch\s*\d*|galaxy\s+ring|s\s*pen|stylus|bluetooth|ble\s+device)\b|\b(?:case|left|right|[lr])\s*[:\-]?\s*\d{1,3}\s*%|배터리|충전|버즈|워치|이어버드|블루투스|батаре\p{L}*|заряд\p{L}*|наушник\p{L}*|часы|电量|電量|电池|電池|充电|充電|耳机|耳機|手表|手錶|bater[ií]a|akku|batteria|şarj|\bpil\b)""",
        RegexOption.IGNORE_CASE
    )

    private val accessoryPackageHints = setOf(
        "wearable",
        "galaxywearable",
        "buds",
        "bluetooth",
        "smartthings",
        "accessory",
        "spen",
        "airpods",
        "headset",
        "watchplugin",
        "gear"
    )

    fun detectTransferDirection(title: String, text: String): TransferDirection {
        val normalizedTitle = title.trim()
        if (normalizedTitle.isNotEmpty()) {
            val titleUpload = uploadDirectionPattern.find(normalizedTitle)
            val titleDownload = downloadDirectionPattern.find(normalizedTitle)
            when {
                titleUpload != null && titleDownload == null -> return TransferDirection.UPLOAD
                titleDownload != null && titleUpload == null -> return TransferDirection.DOWNLOAD
                titleUpload != null && titleDownload != null -> {
                    return if (titleUpload.range.first <= titleDownload.range.first) {
                        TransferDirection.UPLOAD
                    } else {
                        TransferDirection.DOWNLOAD
                    }
                }
            }
        }

        val combined = "$normalizedTitle $text".trim()
        if (combined.isEmpty()) {
            return TransferDirection.NONE
        }
        val bodyUpload = uploadDirectionPattern.find(combined)
        val bodyDownload = downloadDirectionPattern.find(combined)
        return when {
            bodyUpload != null && bodyDownload == null -> TransferDirection.UPLOAD
            bodyDownload != null && bodyUpload == null -> TransferDirection.DOWNLOAD
            bodyUpload != null && bodyDownload != null -> {
                if (bodyUpload.range.first <= bodyDownload.range.first) {
                    TransferDirection.UPLOAD
                } else {
                    TransferDirection.DOWNLOAD
                }
            }
            else -> TransferDirection.NONE
        }
    }

    fun formatProgressShortText(percent: Int, direction: TransferDirection): String {
        val clamped = percent.coerceIn(0, 100)
        return when (direction) {
            TransferDirection.UPLOAD -> "↑$clamped%"
            TransferDirection.DOWNLOAD -> "↓$clamped%"
            TransferDirection.NONE -> "$clamped%"
        }
    }

    fun formatIndeterminateShortText(direction: TransferDirection): String? {
        return when (direction) {
            TransferDirection.UPLOAD -> "↑"
            TransferDirection.DOWNLOAD -> "↓"
            TransferDirection.NONE -> null
        }
    }

    fun isActiveTransferOrUpdateContext(text: String): Boolean {
        if (text.isBlank()) {
            return false
        }
        return activeTransferOrUpdatePattern.containsMatchIn(text)
    }

    fun isBatteryOrAccessoryPercentageContext(
        packageName: String,
        textLower: String,
        percentStart: Int = -1,
        percentEnd: Int = -1,
        windowSize: Int = 80
    ): Boolean {
        if (textLower.isBlank()) {
            return false
        }
        val window = if (percentStart >= 0 && percentEnd > percentStart && percentEnd <= textLower.length) {
            val start = (percentStart - windowSize).coerceAtLeast(0)
            val end = (percentEnd + windowSize).coerceAtMost(textLower.length)
            textLower.substring(start, end)
        } else {
            textLower
        }

        if (isActiveTransferOrUpdateContext(window)) {
            return false
        }

        if (batteryOrAccessoryPattern.containsMatchIn(window) ||
            batteryOrAccessoryPattern.containsMatchIn(textLower)
        ) {
            return !isActiveTransferOrUpdateContext(textLower)
        }

        val packageLower = packageName.lowercase(Locale.ROOT)
        if (accessoryPackageHints.any(packageLower::contains) &&
            !isActiveTransferOrUpdateContext(textLower)
        ) {
            return true
        }

        return false
    }

    fun isBatteryStatusNotification(packageName: String, text: String): Boolean {
        if (text.isBlank() || isActiveTransferOrUpdateContext(text)) {
            return false
        }
        return isBatteryOrAccessoryPercentageContext(
            packageName = packageName,
            textLower = text.lowercase(Locale.ROOT)
        )
    }
}
