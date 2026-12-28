// Runs the real ConversationEngine.kt on the JVM:
// kotlinc app/src/main/java/com/musenger/app/data/ConversationEngine.kt tests/ReplyFilterTest.kt -include-runtime -d t.jar && java -jar t.jar
package com.musenger.app.data

const val ME = "user_01"

fun main() {
    val e = ConversationEngine
    var fail = 0
    var n = 0
    fun check(name: String, ok: Boolean) { n++; if (!ok) { fail++; println("FAIL $name") } }

    for (s in listOf("IGNORE", "ignore", " Ignore. ", "IGNORE!!!", "IGNORE 🙂", "IGNORE 🤷🏽‍♀️", "**IGNORE**", "[IGNORE]", "\"IGNORE\"", "IGNORE ❤️", "IGNORE।"))
        check("silent: $s", e.isIgnoreReply(s))
    for (s in listOf("Ignore him, he is joking", "I will ignore that", "IGNORED", "wait", "ok", ""))
        check("real: $s", !e.isIgnoreReply(s))
    check("wait token", e.isWaitReply("WAIT.") && !e.isWaitReply("Wait 😅"))

    val sent = e.deliveryText("Mikasa", "kemon acho\nsobai?", false, senderId = "agent_02", recipientName = "Rem", recipientId = "agent_01")
    check("uid prompt", sent == "[Mikasa(2) to Rem(1), reply max 30 words, keep the chat going, IGNORE only if duplicate, end your reply with (1)] kemon acho sobai? (2)")
    fun clean(c: String, s: String = sent, a: String = "Rem") = e.cleanCapture(c, s, a)
    check("echo", clean("You:$sent") == "")
    check("echo rewrapped", clean("You: " + sent.replace(" (", "\n(")) == "")
    check("echo then reply", clean("$sent\nbhalo achi") == "bhalo achi")
    check("cut-off echo", clean("You:[Musenger group] Anya: hi\nRelevant hole nijer") == "")
    val old = "[Musenger group] Anya: hi all\nRelevant hole nijer moto short reply dao (1-3 line, max 30 words, no recap/quote/label). " +
        "Relevant na hole, ba already bola hoye gele, sudhu IGNORE lekho, ar kichu na."
    check("legacy echo", clean("You:$old", "hi") == "")
    val oldNamed = "[Musenger group] Anya: @rem hi\nTumake mention korse, reply dao (1-3 line, max 30 words, no recap/quote/label)."
    check("legacy mention echo", clean("You:$oldNamed", "hi") == "")
    check("legacy echo + reply", clean(old + "\nhey Anya", "hi") == "hey Anya")
    check("user echo", clean("You: hi", "hi") == "")
    check("same words as user are a reply", clean("hi", "hi") == "hi")
    check("name label", clean("Rem: IGNORE") == "IGNORE (2)" || clean("Rem: IGNORE") == "IGNORE" && clean("You: x\nok", "hi") == "x\nok")
    check("assistant label", clean("Assistant messagehi jaan 🌸", "hi") == "hi jaan 🌸")
    check("plain reply untouched", clean("Ha, ami dekhchi. Anya tumi QA koro.") == "Ha, ami dekhchi. Anya tumi QA koro.")
    check("same reply", e.sameReply("Sorry  beb", "sorry beb") && !e.sameReply("sorry", "sorry!"))
    println("${n - fail}/$n pass")
    if (fail > 0) kotlin.system.exitProcess(1)
}
