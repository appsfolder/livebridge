package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveActionPolicyTest {

    @Test
    fun `prioritizes reply and mark as read and infers semantic actions`() {
        val actions = listOf(
            LiveActionPolicy.ActionMetadata(0, "Mute", LiveActionPolicy.SEMANTIC_ACTION_MUTE, false),
            LiveActionPolicy.ActionMetadata(1, "Archive", LiveActionPolicy.SEMANTIC_ACTION_ARCHIVE, false),
            LiveActionPolicy.ActionMetadata(2, "Mark as read", LiveActionPolicy.SEMANTIC_ACTION_NONE, false),
            LiveActionPolicy.ActionMetadata(3, "Reply", LiveActionPolicy.SEMANTIC_ACTION_NONE, true)
        )

        val selected = LiveActionPolicy.selectAndOrder(actions, maxActions = 3)
        assertEquals(3, selected.size)
        assertEquals(3, selected[0].index)
        assertEquals(LiveActionPolicy.ActionKind.REPLY, selected[0].kind)
        assertEquals(LiveActionPolicy.SEMANTIC_ACTION_REPLY, selected[0].inferredSemanticAction)
        assertTrue(selected[0].shouldDismissMirror)

        assertEquals(2, selected[1].index)
        assertEquals(LiveActionPolicy.ActionKind.MARK_AS_READ, selected[1].kind)
        assertEquals(LiveActionPolicy.SEMANTIC_ACTION_MARK_AS_READ, selected[1].inferredSemanticAction)
        assertTrue(selected[1].shouldDismissMirror)

        assertEquals(0, selected[2].index)
    }

    @Test
    fun `preserves reminder actions order and marks complete snooze cancel as terminal`() {
        val actions = listOf(
            LiveActionPolicy.ActionMetadata(0, "Complete", LiveActionPolicy.SEMANTIC_ACTION_NONE, false),
            LiveActionPolicy.ActionMetadata(1, "Snooze", LiveActionPolicy.SEMANTIC_ACTION_NONE, false),
            LiveActionPolicy.ActionMetadata(2, "Cancel", LiveActionPolicy.SEMANTIC_ACTION_NONE, false)
        )

        val selected = LiveActionPolicy.selectAndOrder(actions, maxActions = 3)
        assertEquals(listOf(0, 1, 2), selected.map { it.index })
        selected.forEach { item ->
            assertEquals(LiveActionPolicy.ActionKind.TERMINAL_INTERACTIVE, item.kind)
            assertTrue(item.shouldDismissMirror)
        }
    }

    @Test
    fun `recognizes multilingual mark as read and reminder actions`() {
        val italianRead = LiveActionPolicy.classify("Segna come già letto", LiveActionPolicy.SEMANTIC_ACTION_NONE, false)
        assertEquals(LiveActionPolicy.ActionKind.MARK_AS_READ, italianRead.kind)
        assertTrue(italianRead.shouldDismissMirror)

        val russianSnooze = LiveActionPolicy.classify("Отложить", LiveActionPolicy.SEMANTIC_ACTION_NONE, false)
        assertEquals(LiveActionPolicy.ActionKind.TERMINAL_INTERACTIVE, russianSnooze.kind)
        assertTrue(russianSnooze.shouldDismissMirror)

        val germanDone = LiveActionPolicy.classify("Erledigt", LiveActionPolicy.SEMANTIC_ACTION_NONE, false)
        assertEquals(LiveActionPolicy.ActionKind.TERMINAL_INTERACTIVE, germanDone.kind)
        assertTrue(germanDone.shouldDismissMirror)
    }

    @Test
    fun `keeps media and non-terminal call controls alive while dismissing on hang up`() {
        val pause = LiveActionPolicy.classify("Pause", LiveActionPolicy.SEMANTIC_ACTION_NONE, false, preferMediaControls = true)
        assertEquals(LiveActionPolicy.ActionKind.NON_TERMINAL, pause.kind)
        assertFalse(pause.shouldDismissMirror)

        val muteCall = LiveActionPolicy.classify("Mute", LiveActionPolicy.SEMANTIC_ACTION_NONE, false, callMirrorActive = true)
        assertFalse(muteCall.shouldDismissMirror)

        val endCall = LiveActionPolicy.classify("Hang up", LiveActionPolicy.SEMANTIC_ACTION_NONE, false, callMirrorActive = true)
        assertTrue(endCall.shouldDismissMirror)
    }

    @Test
    fun `deduplicates wearable extender actions preferring the one with remote input`() {
        val actions = listOf(
            LiveActionPolicy.ActionMetadata(0, "Reply", LiveActionPolicy.SEMANTIC_ACTION_NONE, false),
            LiveActionPolicy.ActionMetadata(1, "Mark as read", LiveActionPolicy.SEMANTIC_ACTION_MARK_AS_READ, false),
            LiveActionPolicy.ActionMetadata(2, "Reply", LiveActionPolicy.SEMANTIC_ACTION_REPLY, true)
        )

        val selected = LiveActionPolicy.selectAndOrder(actions, maxActions = 3)
        assertEquals(2, selected.size)
        assertEquals(2, selected[0].index)
        assertEquals(1, selected[1].index)
    }
}
