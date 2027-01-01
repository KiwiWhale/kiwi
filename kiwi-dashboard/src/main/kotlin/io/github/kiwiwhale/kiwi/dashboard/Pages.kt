package io.github.kiwiwhale.kiwi.dashboard

private const val STYLE = """
body{margin:0;background:#12343B;color:#F4FBE4;font:16px/1.5 system-ui,sans-serif}
main{max-width:34rem;margin:0 auto;padding:2rem 1rem}
h1{font-size:1.5rem}
h2{margin:2.5rem 0 0;font-size:1.15rem}
label{display:block;margin-top:1rem;font-weight:600}
small{display:block;opacity:.75;font-weight:400}
input:not([type=checkbox]),select,textarea{box-sizing:border-box;width:100%;margin-top:.25rem;padding:.5rem;
font:inherit;color:#12343B;background:#F4FBE4;border:0;border-radius:4px}
input[type=checkbox]{width:1.1rem;height:1.1rem;accent-color:#9BD33F}
button{margin-top:1.25rem;padding:.55rem 1.4rem;font:inherit;font-weight:700;color:#12343B;
background:#9BD33F;border:0;border-radius:4px;cursor:pointer}
:focus-visible{outline:2px solid #9BD33F;outline-offset:2px}
p.note{border-left:3px solid #9BD33F;padding-left:.75rem}
"""

internal fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&#39;")

internal fun page(body: String) = """<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Settings</title>
<style>$STYLE</style></head><body><main>$body</main></body></html>"""

internal fun message(text: String) = page("<p class=\"note\">${text.escaped()}</p>")

internal fun loginPage(key: String) = page(
    """<h1>Server settings</h1><form method="post" action="/login">
<input type="hidden" name="key" value="${key.escaped()}"><button>Open settings</button></form>""",
)

internal fun settingsPage(
    sections: List<Pair<Section, List<Section.Input>>>, token: String, note: String?,
) = page(buildString {
    append("<h1>Server settings</h1>")
    note?.let { append("<p class=\"note\" role=\"status\">${it.escaped()}</p>") }
    for ([section, inputs] in sections) {
        append("<h2>${section.title.escaped()}</h2><form method=\"post\" action=\"/save\">")
        append("<input type=\"hidden\" name=\"_token\" value=\"$token\">")
        append("<input type=\"hidden\" name=\"_section\" value=\"${section.name.escaped()}\">")
        inputs.forEach { append(field(it)) }
        append("<button>Save</button></form>")
    }
})

private fun field(input: Section.Input): String {
    val name = "name=\"${input.id.escaped()}\""
    val value = input.value.escaped()
    val control = when {
        input.kind == Boolean::class -> "<input type=\"checkbox\" $name${if (input.value == "true") " checked" else ""}>"
        input.choices.isNotEmpty() -> input.choices.joinToString("", "<select $name>", "</select>") {
            val selected = if (it == input.value) " selected" else ""
            "<option value=\"${it.escaped()}\"$selected>${if (it.isEmpty()) "-" else words(it.lowercase()).escaped()}</option>"
        }
        input.long -> "<textarea rows=\"4\" $name>$value</textarea>"
        else -> "<input type=\"text\" $name value=\"$value\">"
    }
    val description = if (input.description.isEmpty()) "" else "<small>${input.description.escaped()}</small>"
    return "<label>${input.label.escaped()}$description$control</label>"
}
