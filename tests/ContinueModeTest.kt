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
    // Normal cap blocks deep chain; continue mode allows it.
    check("normal cap", e.gate(7, 12, 4, 0, now, now, false) == ConversationEngine.Decision.IGNORE)
    check("continue allows", e.gate(7, 12, 4, 0, now, now, false, true) == ConversationEngine.Decision.RESPOND)
    check("continue safety cap", e.gate(201, 0, 0, 0, now, now, false, true) == ConversationEngine.Decision.IGNORE)
    println("ContinueModeTest $n checks, $fail fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
