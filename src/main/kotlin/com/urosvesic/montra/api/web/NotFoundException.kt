package com.urosvesic.montra.api.web

/** Also used when a resource exists but belongs to another user (never reveal that). */
class NotFoundException(message: String) : RuntimeException(message)
