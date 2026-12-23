package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandsTest {
    private fun play(root: Int, code: String) = VoiceCommand.Play(Chord(root, Chords.byCode(code)))

    @Test fun chordsWithAndWithoutWakeWord() {
        assertEquals(play(2, "m"), VoiceCommands.parse("dron re menor"))
        assertEquals(play(2, "m"), VoiceCommands.parse("re menor"))
        assertEquals(play(10, "m7(b5)"), VoiceCommands.parse("si bemoll menor setena quinta disminuïda"))
        assertEquals(play(1, "nota"), VoiceCommands.parse("dron do sostingut"))
        assertEquals(play(2, "nota"), VoiceCommands.parse("re"))
        assertEquals(play(4, "nota"), VoiceCommands.parse("dron mi nota sola"))
        assertEquals(play(4, "nota"), VoiceCommands.parse("nota sola mi"))
        assertEquals(play(10, "nota"), VoiceCommands.parse("dron nota sola si bemoll"))
        assertEquals(play(0, "semidis"), VoiceCommands.parse("do semi disminuït"))
        assertEquals(play(6, "buit"), VoiceCommands.parse("sol bemoll buit"))
    }

    @Test fun otherCommands() {
        assertEquals(VoiceCommand.Stop, VoiceCommands.parse("dron para"))
        assertEquals(VoiceCommand.Louder, VoiceCommands.parse("més fort"))
        assertEquals(VoiceCommand.Tuning(true), VoiceCommands.parse("dron mode natural"))
        assertEquals(VoiceCommand.Tuning(false), VoiceCommands.parse("dron afinació temperada"))
        assertEquals(VoiceCommand.Tuning(false), VoiceCommands.parse("dron mode temperat"))
        assertEquals(VoiceCommand.Next, VoiceCommands.parse("dron següent"))
        assertEquals(VoiceCommand.Previous, VoiceCommands.parse("anterior"))
    }

    @Test fun rejectsTheRest() {
        assertNull(VoiceCommands.parse(""))
        assertNull(VoiceCommands.parse("[unk]"))
        assertNull(VoiceCommands.parse("re major sona bé avui"))
        assertNull(VoiceCommands.parse("dron"))
        assertNull(VoiceCommands.parse("dron nota sola"))
        assertNull(VoiceCommands.parse("mi major nota sola"))
    }

    @Test fun everyGrammarPhraseParses() {
        val g = VoiceCommands.grammar().filter { it != "[unk]" }
        assertEquals(2 * (17 * (Chords.TYPES.size + 2) + 9), g.size)
        g.forEach { assertTrue(it, VoiceCommands.parse(it) != null) }
    }
}

class SoundCheckTest {
    @Test fun wakeWordRequiredInContinuousMode() {
        assertNull(VoiceCommands.parse("re menor", requireWake = true))
        assertEquals(VoiceCommand.Play(Chord(2, Chords.byCode("m"))), VoiceCommands.parse("dron re menor", requireWake = true))
    }

    @Test fun verdicts() {
        // Valors de les preses de Jordi: veu ~ -22 dB
        assertEquals(SoundCheck.Verdict.BAD, SoundCheck.Result(-7.5, -22.0, "dron do major").verdict)
        assertEquals(SoundCheck.Verdict.TIGHT, SoundCheck.Result(-30.0, -22.0, "dron do major").verdict)
        assertEquals(SoundCheck.Verdict.GOOD, SoundCheck.Result(-35.0, -22.0, "dron do major").verdict)
    }

    @Test fun levels() {
        val buf = ShortArray(1600) { (16384 * kotlin.math.sin(it * 0.3)).toInt().toShort() }   // sinus a mitja escala
        val l = SoundCheck.frameLevels(buf, buf.size, 16000)
        assertEquals(2, l.size)
        assertEquals(-9.0, l[0], 0.2)                    // 20·log10(0,5/√2) ≈ −9 dBFS
        assertEquals(-9.0, SoundCheck.meanDb(l), 0.2)
        assertEquals(-20.0, SoundCheck.voiceDb(List(9) { -60.0 } + List(3) { -20.0 }), 1e-9)
    }
}
