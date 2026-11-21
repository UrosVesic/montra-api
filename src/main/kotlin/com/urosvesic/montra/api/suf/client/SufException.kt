package com.urosvesic.montra.api.suf.client

/**
 * A SUF (fiscal receipt service) call failed. [message] is safe to show to the user;
 * [rejected] is true when SUF answered 4xx (bad/unknown link), false when it was unreachable,
 * 5xx, or returned something we could not read. [sufStatus] is SUF's HTTP status, or null when
 * there was no HTTP response (unreachable) or the response was 2xx but unusable.
 */
class SufException(
    message: String,
    val rejected: Boolean,
    val sufStatus: Int? = null,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
