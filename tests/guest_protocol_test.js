// Guest invite protocol proof: simulated phone-host <-> web-guest round-trip
// through the real public broker (EMQX WSS), AES-256-GCM sealed payloads.
// Wrong key must fail to decrypt. Run: node tests/guest_protocol_test.js
"use strict";
const BROKER = "wss://broker.emqx.io:8084/mqtt";
const room = [...crypto.getRandomValues(new Uint8Array(16))].map(b => b.toString(16).padStart(2, "0")).join("");
const rawKey = crypto.getRandomValues(new Uint8Array(32));
let checks = 0, fails = 0;
const check = (name, ok) => { checks++; if (!ok) { fails++; console.log("FAIL", name); } else console.log("ok  ", name); };

const b64u = bytes => { let s = ""; bytes.forEach(b => s += String.fromCharCode(b)); return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, ""); };
const unb64u = s => { s = s.replace(/-/g, "+").replace(/_/g, "/"); while (s.length % 4) s += "="; const bin = atob(s); return Uint8Array.from(bin, c => c.charCodeAt(0)); };
async function seal(key, obj) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, new TextEncoder().encode(JSON.stringify(obj))));
  const out = new Uint8Array(12 + ct.length); out.set(iv); out.set(ct, 12);
  return b64u(out);
}
async function openSealed(key, text) {
  try {
    const raw = unb64u(text.trim());
    const pt = await crypto.subtle.decrypt({ name: "AES-GCM", iv: raw.slice(0, 12) }, key, raw.slice(12));
    return JSON.parse(new TextDecoder().decode(pt));
  } catch { return null; }
}

const enc = new TextEncoder(), dec = new TextDecoder();
const encLen = n => { const o = []; do { let b = n % 128; n = Math.floor(n / 128); if (n) b |= 0x80; o.push(b); } while (n); return o; };
const utf = s => { const b = enc.encode(s); return [b.length >> 8, b.length & 255, ...b]; };
const packet = (h, body) => new Uint8Array([h, ...encLen(body.length), ...body]);

function mqttClient(clientId, subscribeTopic, onMsg) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(BROKER, ["mqtt"]);
    ws.binaryType = "arraybuffer";
    let buf = new Uint8Array(0);
    const timer = setTimeout(() => reject(new Error("connect timeout " + clientId)), 20000);
    ws.onopen = () => ws.send(packet(0x10, [...utf("MQTT"), 4, 0x02, 0, 30, ...utf(clientId)]));
    ws.onerror = () => reject(new Error("ws error " + clientId));
    ws.onmessage = e => {
      const data = new Uint8Array(e.data);
      const merged = new Uint8Array(buf.length + data.length);
      merged.set(buf); merged.set(data, buf.length); buf = merged;
      while (buf.length >= 2) {
        let mult = 1, len = 0, i = 1, digit;
        do { if (i >= buf.length) return; digit = buf[i++]; len += (digit & 127) * mult; mult *= 128; } while (digit & 128);
        if (buf.length < i + len) return;
        const header = buf[0], body = buf.slice(i, i + len);
        buf = buf.slice(i + len);
        const type = header & 0xF0;
        if (type === 0x20) {
          if (body[1] !== 0) return reject(new Error("connack refused"));
          ws.send(packet(0x82, [0, 1, ...utf(subscribeTopic), 0]));
        } else if (type === 0x90) {
          clearTimeout(timer);
          resolve({
            publish: (topic, payload) => ws.send(packet(0x30, [...utf(topic), ...enc.encode(payload)])),
            close: () => ws.close(),
          });
        } else if (type === 0x30) {
          const tl = (body[0] << 8) | body[1];
          onMsg(dec.decode(body.slice(2, 2 + tl)), dec.decode(body.slice(2 + tl)));
        }
      }
    };
  });
}

const waitFor = (fn, ms = 15000) => new Promise((resolve, reject) => {
  const t0 = Date.now();
  const iv = setInterval(() => {
    const v = fn();
    if (v) { clearInterval(iv); resolve(v); }
    else if (Date.now() - t0 > ms) { clearInterval(iv); reject(new Error("waitFor timeout")); }
  }, 100);
});

(async () => {
  const key = await crypto.subtle.importKey("raw", rawKey, "AES-GCM", false, ["encrypt", "decrypt"]);
  const wrongKey = await crypto.subtle.importKey("raw", crypto.getRandomValues(new Uint8Array(32)), "AES-GCM", false, ["encrypt", "decrypt"]);
  const gTopic = `musenger/v1/${room}/g`, hTopic = `musenger/v1/${room}/h`;

  // Crypto unit checks first (no broker).
  const sealedUnit = await seal(key, { t: "msg", text: "hello beb" });
  check("seal/open round-trip", (await openSealed(key, sealedUnit))?.text === "hello beb");
  check("wrong key cannot decrypt", (await openSealed(wrongKey, sealedUnit)) === null);
  check("ciphertext hides plaintext", !sealedUnit.includes("hello"));

  const hostInbox = [], guestInbox = [], rawOnWire = [];
  const host = await mqttClient("musenger-host-test", gTopic, (t, p) => { rawOnWire.push(p); hostInbox.push(p); });
  const guest = await mqttClient("musenger-guest-test", hTopic, (t, p) => { rawOnWire.push(p); guestInbox.push(p); });
  check("host+guest connected to broker", true);

  // Guest hello -> host; host history -> guest.
  guest.publish(gTopic, await seal(key, { t: "hello", gid: "abc123", name: "Bhai" }));
  const helloRaw = await waitFor(() => hostInbox.shift());
  const hello = await openSealed(key, helloRaw);
  check("guest hello reaches host decrypted", hello?.t === "hello" && hello?.name === "Bhai");

  host.publish(hTopic, await seal(key, { t: "history", title: "Team Core", msgs: [{ id: 201, senderId: "agent_01", name: "Rem", text: "hi bhai", time: "31 Dec, 3:30 PM", origin: "AGENT" }] }));
  const hist = await openSealed(key, await waitFor(() => guestInbox.shift()));
  check("history sync reaches guest", hist?.t === "history" && hist?.msgs?.[0]?.text === "hi bhai");

  // Guest chat -> host; host ack + agent reply -> guest.
  guest.publish(gTopic, await seal(key, { t: "msg", gid: "abc123", name: "Bhai", text: "@rem kemon aso", mid: "m1" }));
  const gmsg = await openSealed(key, await waitFor(() => hostInbox.shift()));
  check("guest message reaches host", gmsg?.text === "@rem kemon aso" && gmsg?.mid === "m1");

  host.publish(hTopic, await seal(key, { t: "ack", mid: "m1", id: 202 }));
  host.publish(hTopic, await seal(key, { t: "msg", msg: { id: 203, senderId: "agent_01", name: "Rem", text: "valo achi bhai", time: "31 Dec, 3:31 PM", origin: "AGENT" } }));
  const ack = await openSealed(key, await waitFor(() => guestInbox.shift()));
  const reply = await openSealed(key, await waitFor(() => guestInbox.shift()));
  check("ack reaches guest", ack?.t === "ack" && ack?.id === 202);
  check("agent reply streams to guest", reply?.msg?.text === "valo achi bhai");

  // Eavesdropper with wrong key sees only ciphertext.
  let leaked = 0;
  for (const raw of rawOnWire) if (await openSealed(wrongKey, raw)) leaked++;
  check("wrong key decrypts nothing on the wire", leaked === 0);
  check("no plaintext chat on the wire", rawOnWire.every(r => !r.includes("kemon") && !r.includes("valo")));

  host.close(); guest.close();
  console.log(`guest_protocol_test: ${checks} checks, ${fails} fail`);
  process.exit(fails ? 1 : 0);
})().catch(e => { console.log("ERROR", e.message); process.exit(1); });
