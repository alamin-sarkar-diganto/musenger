// kotlinc app/src/main/java/com/musenger/app/data/ConversationEngine.kt tests/ContinueModeTest.kt -include-runtime -d t.jar && java -jar t.jar
package com.musenger.app.data
const val ME = "user_01"
fun main() {
    val e = ConversationEngine
    var fail = 0; var n = 0
    fun check(name: String, ok: Boolean) { n++; if (!ok) { fail++; println("FAIL $name") } }
    for (s in listOf("cholo", "Cholo!", "@everyone cholo", "choluk", "continue", "cholo sobai"))
        check("continue: $s", e.flowCommand(s) == ConversationEngine.FlowCommand.CONTINUE)
    for (s in listOf("off", "Off.", "stop", "tham", "off kore dew"))
        check("stop: $s", e.flowCommand(s) == ConversationEngine.FlowCommand.STOP)
    for (s in listOf("hi", "cholo amra bazar e jai ekhon", "offtopic kotha bolo", ""))
        check("none: $s", e.flowCommand(s) == ConversationEngine.FlowCommand.NONE)
    val now = System.currentTimeMillis()
    // Full freedom (v0.3.9): no cap/cooldown/TTL ever blocks, cholo or not.
    check("deep chain allowed", e.gate(100000, 100000, 100000, now, now, now - 86_400_000, false) == ConversationEngine.Decision.RESPOND)
    check("cooldown no drop", e.gate(1, 0, 0, now, now + 1, now, false) == ConversationEngine.Decision.RESPOND)
    check("dedupe still blocks", e.gate(1, 0, 0, 0, now, now, true) == ConversationEngine.Decision.IGNORE)
    check("ignore kept", e.isIgnoreReply("IGNORE") && e.isIgnoreReply(" ignore. "))
    check("delivery keeps chat going", e.deliveryText("Rem", "hi", false).contains("keep the chat going"))
    check("new prompt stripped", e.cleanCapture("[Rem] hi (reply max 30 words, keep the chat going; IGNORE only if duplicate)", "[Rem] hi (reply max 30 words, keep the chat going; IGNORE only if duplicate)", "Mikasa") == "")
    check("old prompt still junk", e.hasPromptText("[Rem] hi (reply max 30 words, or IGNORE)"))
    println("ContinueModeTest $n checks, $fail fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
