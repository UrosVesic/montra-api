package com.urosvesic.montra.api.web

import com.urosvesic.montra.api.suf.client.SufException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(NotFoundException::class)
    fun notFound(e: NotFoundException): ProblemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.message)

    @ExceptionHandler(IllegalArgumentException::class)
    fun badRequest(e: IllegalArgumentException): ProblemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message)

    /** 422: the link was valid but SUF rejected it; 502: SUF failed or is unreachable. */
    @ExceptionHandler(SufException::class)
    fun suf(e: SufException): ProblemDetail =
        ProblemDetail
            .forStatusAndDetail(
                if (e.rejected) HttpStatus.UNPROCESSABLE_CONTENT else HttpStatus.BAD_GATEWAY,
                e.message,
            ).apply { e.sufStatus?.let { setProperty("sufStatus", it) } }
}
