package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.FieldError
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Absolute tolerance: for spec rows, half a unit of the last digit shown. */
internal fun assertNear(expected: Double, actual: Double, tolerance: Double, what: String) {
    assertTrue(
        abs(expected - actual) <= tolerance,
        "$what: expected $expected ± $tolerance, got $actual"
    )
}

/** Relative tolerance 1e-9, for values with no display precision in the spec. */
internal fun assertClose(expected: Double, actual: Double, what: String) {
    val tol = 1e-9 * max(1.0, abs(expected))
    assertTrue(abs(expected - actual) <= tol, "$what: expected $expected, got $actual")
}

internal fun assertConc(expectedValue: Double, expectedUnit: ConcUnit, actual: Conc, what: String) {
    assertEquals(expectedUnit, actual.unit, "$what: unit")
    assertClose(expectedValue, actual.value, "$what: value")
}

internal fun assertHasWarning(warnings: List<String>, what: String) {
    assertTrue(warnings.isNotEmpty(), "$what: expected a warning, got none")
}

internal fun assertNoWarnings(warnings: List<String>, what: String) {
    assertTrue(warnings.isEmpty(), "$what: expected no warnings, got $warnings")
}

/** Some error names [field]. */
internal fun assertErrorOn(errors: List<FieldError>, field: String) {
    assertTrue(
        errors.any { it.field == field },
        "expected a FieldError on \"$field\", got $errors"
    )
}

/** Some error names one of [fields] (used where the spec doesn't say which one). */
internal fun assertErrorOnOneOf(errors: List<FieldError>, fields: Set<String>) {
    assertTrue(
        errors.any { it.field in fields },
        "expected a FieldError on one of $fields, got $errors"
    )
}
