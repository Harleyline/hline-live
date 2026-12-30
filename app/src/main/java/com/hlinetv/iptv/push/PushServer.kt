package com.hlinetv.iptv.push

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.net.URLDecoder

/**
 * Embedded LAN HTTP server. Phones or Macs on the same Wi-Fi open http://<TV-IP>:8737/
 * to push M3U/TXT playlists and EPG URLs directly to the TV.
 */
class PushServer(
    private val scope: CoroutineScope,
    private val onSubmitted: (playlistUrl: String, epgUrl: String, name: String) -> Unit,
    private val pageStrings: PhonePageStrings,
) : NanoHTTPD(PORT) {

    data class PhonePageStrings(
        val title: String,
        val playlistUrl: String,
        val epgUrl: String,
        val name: String,
        val send: String,
        val sent: String,
    )

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri ?: "/"
        return when (uri) {
            "/" -> serveForm()
            "/add" -> handleAdd(session)
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "not found")
        }
    }

    private fun serveForm(): Response {
        val s = pageStrings
        val html = """
<!doctype html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${s.title}</title>
<style>
  body{font-family:-apple-system,BlinkMacSystemFont,sans-serif;background:#0C0E13;color:#F3F5F8;margin:0;padding:24px;max-width:600px;margin:0 auto}
  h1{font-size:22px;margin:0 0 18px}
  .card{background:#181C24;border:1px solid rgba(255,255,255,.1);border-radius:14px;padding:18px;margin-bottom:20px}
  label{display:block;margin:12px 0 6px;color:#A8B2C1;font-size:13px}
  input{width:100%;box-sizing:border-box;padding:12px;border-radius:10px;border:1px solid #2A3140;background:#101319;color:#fff;font-size:15px;font-family:inherit}
  button{margin-top:16px;width:100%;padding:13px;border:none;border-radius:11px;background:#3D9BE9;color:#fff;font-size:16px;font-weight:600;cursor:pointer}
  .done{margin-top:12px;color:#30D158;display:none;text-align:center;font-size:14px}
</style>
</head>
<body>
<h1>${s.title}</h1>

<div class="card">
<form onsubmit="return submitForm()">
  <label>${s.playlistUrl}</label>
  <input id="playlist" autocapitalize="off" autocorrect="off" spellcheck="false" placeholder="http://.../playlist.m3u8">
  <label>${s.epgUrl}</label>
  <input id="epg" autocapitalize="off" autocorrect="off" spellcheck="false" placeholder="http://.../epg.xml.gz">
  <label>${s.name}</label>
  <input id="name" placeholder="">
  <button type="submit">${s.send}</button>
</form>
<div id="done" class="done">${s.sent}</div>
</div>

<script>
function submitForm(){
  var playlist=document.getElementById('playlist').value.trim();
  if(!playlist) return false;
  var xhr=new XMLHttpRequest();
  xhr.open('POST','/add');
  xhr.setRequestHeader('Content-Type','application/x-www-form-urlencoded');
  xhr.onload=function(){ document.getElementById('done').style.display='block'; };
  xhr.send('playlist='+encodeURIComponent(playlist)
    +'&epg='+encodeURIComponent(document.getElementById('epg').value.trim())
    +'&name='+encodeURIComponent(document.getElementById('name').value.trim()));
  return false;
}
</script>
</body>
</html>
""".trimIndent()
        val resp = newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)
        resp.addHeader("Access-Control-Allow-Origin", "*")
        return resp
    }

    private fun extractParams(session: IHTTPSession): Map<String, String> {
        val files = HashMap<String, String>()
        try {
            session.parseBody(files)
        } catch (_: Exception) {
        }
        val params = HashMap<String, String>()
        session.parameters.forEach { (k, v) -> if (v.isNotEmpty()) params[k] = v.last() }
        files["postData"]?.let { params.putAll(parseForm(it)) }
        return params
    }

    private fun handleAdd(session: IHTTPSession): Response {
        val params = extractParams(session)
        val playlist = params["playlist"].orEmpty().trim()
        if (playlist.isEmpty()) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "missing playlist")
        }
        val epg = params["epg"].orEmpty().trim()
        val name = params["name"].orEmpty().trim()
        scope.launch { onSubmitted(playlist, epg, name) }
        val resp = newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "ok")
        resp.addHeader("Access-Control-Allow-Origin", "*")
        return resp
    }

    private fun parseForm(body: String): Map<String, String> {
        val out = HashMap<String, String>()
        body.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                out[k] = v
            }
        }
        return out
    }

    companion object {
        const val PORT = 8737

        fun start(
            context: Context,
            scope: CoroutineScope,
            pageStrings: PhonePageStrings,
            onSubmitted: (String, String, String) -> Unit,
        ): PushServer {
            val server = PushServer(scope, onSubmitted, pageStrings)
            server.start(SOCKET_READ_TIMEOUT, false)
            return server
        }
    }
}
