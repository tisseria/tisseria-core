package com.tisseria.iam.lib.account

internal object AccountJson {
  fun obj(fields: Map<String, String>, arrays: Map<String, List<String>> = emptyMap()): String {
    val parts = buildList {
      fields.forEach { (key, value) -> add("\"${escape(key)}\":\"${escape(value)}\"") }
      arrays.forEach { (key, values) ->
        val items = values.joinToString(",") { "\"${escape(it)}\"" }
        add("\"${escape(key)}\":[$items]")
      }
    }
    return parts.joinToString(prefix = "{", postfix = "}")
  }

  fun flag(json: String, key: String): Boolean? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)""").find(json) ?: return null
    return match.groupValues[1].toBooleanStrict()
  }

  fun text(json: String, key: String): String? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""").find(json) ?: return null
    return unescape(match.groupValues[1])
  }

  fun number(json: String, key: String): Int? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+)""").find(json) ?: return null
    return match.groupValues[1].toIntOrNull()
  }

  fun objects(json: String, arrayKey: String): List<String> {
    val marker = "\"${escape(arrayKey)}\""
    val keyAt = json.indexOf(marker)
    if (keyAt < 0) return emptyList()
    val arrayAt = json.indexOf('[', keyAt + marker.length)
    if (arrayAt < 0) return emptyList()
    val objects = mutableListOf<String>()
    var index = arrayAt + 1
    while (index < json.length) {
      while (index < json.length && json[index].isWhitespace()) index++
      if (index >= json.length || json[index] == ']') break
      if (json[index] == ',') {
        index++
        continue
      }
      if (json[index] != '{') break
      val end = endOfObject(json, index)
      objects += json.substring(index, end + 1)
      index = end + 1
    }
    return objects
  }

  private fun endOfObject(json: String, start: Int): Int {
    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until json.length) {
      val char = json[index]
      if (inString) {
        if (escaped) escaped = false
        else if (char == '\\') escaped = true
        else if (char == '"') inString = false
        continue
      }
      when (char) {
        '"' -> inString = true
        '{' -> depth++
        '}' -> {
          depth--
          if (depth == 0) return index
        }
      }
    }
    return json.lastIndex
  }

  fun stringArray(json: String, key: String): Set<String>? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).find(json)
      ?: return null
    return Regex(""""((?:\\.|[^"\\])*)"""").findAll(match.groupValues[1])
      .map { unescape(it.groupValues[1]) }
      .toSet()
  }

  private fun escape(value: String): String =
    buildString(value.length) {
      value.forEach { char ->
        when (char) {
          '\\' -> append("\\\\")
          '"' -> append("\\\"")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(char)
        }
      }
    }

  private fun unescape(value: String): String =
    buildString(value.length) {
      var index = 0
      while (index < value.length) {
        val char = value[index]
        if (char != '\\' || index + 1 >= value.length) {
          append(char)
          index++
          continue
        }
        when (val next = value[index + 1]) {
          '\\', '"', '/' -> append(next)
          'n' -> append('\n')
          'r' -> append('\r')
          't' -> append('\t')
          'u' -> {
            val hex = value.substring(index + 2, (index + 6).coerceAtMost(value.length))
            if (hex.length == 4) {
              append(hex.toInt(16).toChar())
              index += 6
              continue
            }
            append(next)
          }
          else -> append(next)
        }
        index += 2
      }
    }
}
