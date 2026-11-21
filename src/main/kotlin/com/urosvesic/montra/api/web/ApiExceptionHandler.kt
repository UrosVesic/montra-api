package com.urosvesic.montra.api.web

import com.urosvesic.montra.api.suf.client.SufException
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import tools.jackson.databind.exc.MismatchedInputException

/**
 * Every error is a ProblemDetail whose `detail` is safe to show to the user and whose `code`
 * lets the frontend branch. Unexpected exceptions are logged and never expose their message.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE) // before Spring Boot's ProblemDetailsExceptionHandler
class ApiExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(NotFoundException::class)
    fun notFound(e: NotFoundException) = problem(HttpStatus.NOT_FOUND, e.code, e.message)

    @ExceptionHandler(BadRequestException::class)
    fun badRequest(e: BadRequestException) = problem(HttpStatus.BAD_REQUEST, e.code, e.message)

    /** 422: the link was valid but SUF rejected it; 502: SUF failed or is unreachable. */
    @ExceptionHandler(SufException::class)
    fun suf(e: SufException) =
        if (e.rejected) {
            problem(HttpStatus.UNPROCESSABLE_CONTENT, "SUF_REJECTED", e.message)
        } else {
            problem(HttpStatus.BAD_GATEWAY, "SUF_UNAVAILABLE", e.message)
        }.apply { e.sufStatus?.let { setProperty("sufStatus", it) } }

    /** `@Valid` body failed: list every invalid field, e.g. `items[2].unitPrice`. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun invalid(e: MethodArgumentNotValidException) =
        problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some values are invalid. Please check them.").apply {
            setProperty(
                "errors",
                e.bindingResult.fieldErrors.map { mapOf("field" to it.field, "message" to (it.defaultMessage ?: "is invalid")) },
            )
        }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(e: HttpMessageNotReadableException): ProblemDetail {
        val field =
            (e.cause as? MismatchedInputException)
                ?.path
                ?.joinToString("") { ref -> ref.propertyName?.let { ".$it" } ?: "[${ref.index}]" }
                ?.removePrefix(".")
                ?.takeIf { it.isNotEmpty() }
        return problem(
            HttpStatus.BAD_REQUEST,
            "MALFORMED_REQUEST",
            field?.let { "The value of '$it' has the wrong format." } ?: "The request is malformed.",
        ).apply { field?.let { setProperty("errors", listOf(mapOf("field" to it, "message" to "has the wrong format"))) } }
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun typeMismatch(e: MethodArgumentTypeMismatchException) =
        problem(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "The parameter '${e.name}' has an invalid value.")

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun missingParam(e: MissingServletRequestParameterException) =
        problem(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", "The parameter '${e.parameterName}' is required.")

    @ExceptionHandler(Exception::class)
    fun unexpected(e: Exception): ProblemDetail {
        // Spring's own exceptions (405, 415, 404 no handler, …) keep their status and message.
        if (e is ErrorResponse) return e.body.apply { setProperty("code", "REQUEST_ERROR") }
        log.error("Unhandled error", e)
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL", "Something went wrong on our side. Please try again.")
    }

    private fun problem(
        status: HttpStatus,
        code: String,
        detail: String?,
    ) = ProblemDetail.forStatusAndDetail(status, detail).apply { setProperty("code", code) }
}
