package io.github.bookresolver.application.service

public fun validatePage(page: Int, size: Int) {
    require(page in 0..100000 && size in 1..100) { "Page must be 0–100000 and size 1–100" }
}
