package com.appsfolder.livebridge.liveupdate

import java.util.Locale

internal object LiveActionPolicy {
    const val SEMANTIC_ACTION_NONE = 0
    const val SEMANTIC_ACTION_REPLY = 1
    const val SEMANTIC_ACTION_MARK_AS_READ = 2
    const val SEMANTIC_ACTION_MARK_AS_UNREAD = 3
    const val SEMANTIC_ACTION_DELETE = 4
    const val SEMANTIC_ACTION_ARCHIVE = 5
    const val SEMANTIC_ACTION_MUTE = 6
    const val SEMANTIC_ACTION_UNMUTE = 7
    const val SEMANTIC_ACTION_THUMBS_UP = 8
    const val SEMANTIC_ACTION_THUMBS_DOWN = 9
    const val SEMANTIC_ACTION_CALL = 10

    enum class ActionKind {
        REPLY,
        MARK_AS_READ,
        TERMINAL_INTERACTIVE,
        NON_TERMINAL,
        OTHER
    }

    data class ActionMetadata(
        val index: Int,
        val title: String,
        val semanticAction: Int,
        val hasRemoteInput: Boolean
    )

    data class Classification(
        val kind: ActionKind,
        val inferredSemanticAction: Int,
        val shouldDismissMirror: Boolean
    )

    data class SelectedAction(
        val index: Int,
        val kind: ActionKind,
        val inferredSemanticAction: Int,
        val shouldDismissMirror: Boolean
    )

    private val markAsReadPattern = Regex(
        """(^|\b)(mark\s+(?:as\s+)?read|mark\s+read|segna\s+come\s+(?:già\s+)?letto|già\s+letto|прочитано|отметить\s+как\s+прочитан\p{L}*|marcar\s+como\s+le[ií]d[oa]|als\s+gelesen|marquer\s+comme\s+lu|okundu(?:\s+olarak\s+işaretle)?|읽음(?:\s*표시)?|标为已读|標為已讀|已读|已讀)(\b|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val nonTerminalControlPattern = Regex(
        """(^|\b)(play|pause|resume|next|previous|prev|skip|rewind|forward|mute|unmute|speaker|hold|пауза|продолжить|возобновить|играть|далее|назад|без\s+звука|динамик|pausa|riprendi|riproduci|avanti|indietro|muto|vivavoce|pausar|reanudar|reproducir|siguiente|anterior|silenciar|wiedergabe|fortsetzen|weiter|zurück|stummschalten|lautsprecher|일시정지|재생|다음|이전|음소거|暂停|播放|继续|下一首|上一首|静音)(\b|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val terminalInteractivePattern = Regex(
        """(^|\b)(complete[d]?|done|mark\s+(?:as\s+)?done|check\s*off|finish(?:ed)?|snooze|remind(?:\s+me)?\s+later|postpone|cancel|dismiss|delete|remove|archive|clear|close|stop|decline|reject|hang\s*up|end\s*call|disconnect|completa(?:to)?|fatto|posticipa|rimanda|annulla|ignora|elimina|archivia|chiudi|rifiuta|termina|выполнено|готово|завершить|отложить|напомнить\s+позже|отмен\p{L}*|удалить|убрать|архив\p{L}*|закрыть|остановить|отклонить|completar|hecho|posponer|recordar\s+más\s+tarde|cancelar|descartar|eliminar|archivar|cerrar|detener|rechazar|erledigt|abschließen|schlummern|später\s+erinnern|abbrechen|verwerfen|löschen|archivieren|schließen|stoppen|ablehnen|tamamla|ertele|iptal|sil|arşivle|kapat|완료|다시\s*알림|미루기|취소|삭제|보관|닫기|完成|稍后提醒|推迟|取消|删除|归档|关闭|停止)(\b|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val callEndPattern = Regex(
        """(^|\b)(end|end\s*call|hang\s*up|hangup|decline|reject|disconnect|leave|заверш\p{L}*|отбой|сбросить|отклонить|отключ\p{L}*|покинуть|termina|rifiuta|chiudi|finalizar|rechazar|colgar|beenden|auflegen|ablehnen|종료|거절|挂断|掛斷|结束|結束|拒绝|拒絕)(\b|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    fun classify(
        title: String,
        semanticAction: Int,
        hasRemoteInput: Boolean,
        preferMediaControls: Boolean = false,
        callMirrorActive: Boolean = false
    ): Classification {
        val normalized = title.trim()
        if (hasRemoteInput || semanticAction == SEMANTIC_ACTION_REPLY) {
            return Classification(
                kind = ActionKind.REPLY,
                inferredSemanticAction = if (semanticAction == SEMANTIC_ACTION_NONE) {
                    SEMANTIC_ACTION_REPLY
                } else {
                    semanticAction
                },
                shouldDismissMirror = true
            )
        }

        if (semanticAction == SEMANTIC_ACTION_MARK_AS_READ || markAsReadPattern.containsMatchIn(normalized)) {
            return Classification(
                kind = ActionKind.MARK_AS_READ,
                inferredSemanticAction = if (semanticAction == SEMANTIC_ACTION_NONE) {
                    SEMANTIC_ACTION_MARK_AS_READ
                } else {
                    semanticAction
                },
                shouldDismissMirror = true
            )
        }

        if (preferMediaControls) {
            return Classification(
                kind = ActionKind.NON_TERMINAL,
                inferredSemanticAction = semanticAction,
                shouldDismissMirror = false
            )
        }

        if (callMirrorActive) {
            val isEnd = callEndPattern.containsMatchIn(normalized)
            return Classification(
                kind = if (isEnd) ActionKind.TERMINAL_INTERACTIVE else ActionKind.NON_TERMINAL,
                inferredSemanticAction = semanticAction,
                shouldDismissMirror = isEnd
            )
        }

        if (semanticAction == SEMANTIC_ACTION_DELETE ||
            semanticAction == SEMANTIC_ACTION_ARCHIVE ||
            semanticAction == SEMANTIC_ACTION_THUMBS_UP ||
            semanticAction == SEMANTIC_ACTION_THUMBS_DOWN
        ) {
            return Classification(
                kind = ActionKind.TERMINAL_INTERACTIVE,
                inferredSemanticAction = semanticAction,
                shouldDismissMirror = true
            )
        }

        if (nonTerminalControlPattern.containsMatchIn(normalized)) {
            return Classification(
                kind = ActionKind.NON_TERMINAL,
                inferredSemanticAction = semanticAction,
                shouldDismissMirror = false
            )
        }

        if (terminalInteractivePattern.containsMatchIn(normalized)) {
            return Classification(
                kind = ActionKind.TERMINAL_INTERACTIVE,
                inferredSemanticAction = semanticAction,
                shouldDismissMirror = true
            )
        }

        return Classification(
            kind = ActionKind.OTHER,
            inferredSemanticAction = semanticAction,
            shouldDismissMirror = false
        )
    }

    fun selectAndOrder(
        actions: List<ActionMetadata>,
        maxActions: Int,
        preferMediaControls: Boolean = false,
        callMirrorActive: Boolean = false
    ): List<SelectedAction> {
        val safeMax = maxActions.coerceAtLeast(0)
        if (actions.isEmpty() || safeMax == 0) return emptyList()

        // Deduplicate actions that share the same normalized title (e.g. standard + WearableExtender),
        // keeping the entry with RemoteInput when both exist.
        val deduped = linkedMapOf<String, ActionMetadata>()
        for (action in actions) {
            val key = action.title.trim().lowercase(Locale.ROOT)
            val mapKey = if (key.isNotEmpty()) key else "__idx_${action.index}"
            val existing = deduped[mapKey]
            if (existing == null || (action.hasRemoteInput && !existing.hasRemoteInput)) {
                deduped[mapKey] = action
            }
        }

        val classified = deduped.values.map { action ->
            val result = classify(
                title = action.title,
                semanticAction = action.semanticAction,
                hasRemoteInput = action.hasRemoteInput,
                preferMediaControls = preferMediaControls,
                callMirrorActive = callMirrorActive
            )
            SelectedAction(
                index = action.index,
                kind = result.kind,
                inferredSemanticAction = result.inferredSemanticAction,
                shouldDismissMirror = result.shouldDismissMirror
            )
        }

        return classified
            .sortedWith(
                compareBy<SelectedAction> { priorityFor(it.kind) }
                    .thenBy { it.index }
            )
            .take(safeMax)
    }

    private fun priorityFor(kind: ActionKind): Int = when (kind) {
        ActionKind.REPLY -> 0
        ActionKind.MARK_AS_READ -> 1
        else -> 2
    }
}
