package com.tisseria.iam.lib.account

internal object AccountJson {
  fun obj(fields: Map<String, String>): String =
    fields.entries.joinToString(prefix = "{", postfix = "}") { (key, value) ->
      "\"${escape(key)}\":\"${escape(value)}\""
    }

  fun text(json: String, key: String): String? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""").find(json) ?: return null
    return unescape(match.groupValues[1])
  }

  fun number(json: String, key: String): Int? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+)""").find(json) ?: return null
    return match.groupValues[1].toIntOrNull()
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
