package com.urosvesic.montra.api.web

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ResponseStatus

/** Also used when a resource exists but belongs to another user (never reveal that). */
@ResponseStatus(HttpStatus.NOT_FOUND)
class NotFoundException(
    message: String,
) : RuntimeException(message)
