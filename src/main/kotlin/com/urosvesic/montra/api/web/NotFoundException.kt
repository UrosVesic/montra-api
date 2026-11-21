package com.urosvesic.montra.api.web

/** Also used when a resource exists but belongs to another user (never reveal that). [message] is shown to the user. */
class NotFoundException(
    message: String,
    val code: String = "NOT_FOUND",
) : RuntimeException(message)
