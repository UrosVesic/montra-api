package com.urosvesic.montra.api.web

/** Invalid user input. [message] is shown to the user, so keep it readable. */
class BadRequestException(
    message: String,
    val code: String = "BAD_REQUEST",
) : RuntimeException(message)
