package com.ioki.lokalise.api.stubs

val errorJson = """
{
  "error":{
    "message": "Not Found",
    "code": 404
  }
}
""".trimIndent()

val tooManyRequestsJson = """
{
  "error":{
    "message": "Too many requests. Cool your jets and try again in a bit",
    "code": 429
  }
}
""".trimIndent()
