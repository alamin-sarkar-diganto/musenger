// kotlinc app/src/main/java/com/musenger/app/data/GuestCrypto.kt tests/GuestCryptoTest.kt -include-runtime -d t.jar && java -jar t.jar
package com.musenger.app.data

fun main() {
    var fail = 0; var n = 0
    fun check(name: String, ok: Boolean) { n++; if (!ok) { fail++; println("FAIL $name") } }
    val key = GuestCrypto.newKey()
    check("key is 256-bit", key.size == 32)
    check("room is 128-bit hex", GuestCrypto.newRoom().length == 32)
    val sealed = GuestCrypto.seal(key, """{"t":"msg","text":"hello beb"}""")
    check("seal/open round-trip", GuestCrypto.open(key, sealed)?.contains("hello beb") == true)
    check("wrong key fails", GuestCrypto.open(GuestCrypto.newKey(), sealed) == null)
    check("tamper fails", GuestCrypto.open(key, sealed.dropLast(2) + "AA") == null)
    check("garbage fails", GuestCrypto.open(key, "not-base64!!") == null)
    check("fresh IV per seal", GuestCrypto.seal(key, "x") != GuestCrypto.seal(key, "x"))
    check("b64url round-trip", GuestCrypto.unb64url(GuestCrypto.b64url(key))?.contentEquals(key) == true)
    println("GuestCryptoTest $n checks, $fail fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
