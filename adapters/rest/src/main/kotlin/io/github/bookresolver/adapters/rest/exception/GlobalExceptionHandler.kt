package io.github.bookresolver.adapters.rest.exception

import io.github.bookresolver.application.port.exception.NotFoundException
import io.github.bookresolver.domain.exception.ConflictException
import org.springframework.http.*
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.*
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(NotFoundException::class)
    public fun missing(e: NotFoundException): ProblemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.message!!)
    @ExceptionHandler(ConflictException::class)
    public fun conflict(e: ConflictException): ProblemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.message!!)
    @ExceptionHandler(IllegalArgumentException::class)
    public fun invalid(e: IllegalArgumentException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message ?: "Invalid request")
    @ExceptionHandler(MethodArgumentNotValidException::class)
    public fun validation(e: MethodArgumentNotValidException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            e.bindingResult.fieldErrors.joinToString("; ") { "${it.field}: ${it.defaultMessage}" })
    @ExceptionHandler(HttpMessageNotReadableException::class, MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class)
    public fun malformed(e: Exception): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed body or invalid request parameter")
}
