package net.ghoula.melian.extraction

import munit.FunSuite

import net.ghoula.eru.Result
import net.ghoula.melian.{ExtractionError, ExtractionSource}

enum TestColor {
  case Red, Green, Blue
}

enum TestMixed {
  case Plain
  case WithFields(count: Int)
}

class EnumExtractionSpec extends FunSuite {

  test("query param parses a matching enum case label") {
    val result = FromQueryParam[TestColor].parse("Green", "color").attempt.unsafeRunSync()
    assertEquals(result, Result.Success(TestColor.Green))
  }

  test("query param rejects a value that is not a case label") {
    val result = FromQueryParam[TestColor].parse("green", "color").attempt.unsafeRunSync()
    result match {
      case Result.Failure(err) =>
        assertEquals(err.source, ExtractionSource.Query)
        assertEquals(err.field, "color")
        assertEquals(err.message, "invalid enum value")
        assertEquals(err.expected, Some("One of [Red, Green, Blue]"))
        assertEquals(err.actual, Some("green"))
      case other => fail(s"Expected Failure, got $other")
    }
  }

  test("path segment parses a matching enum case label") {
    val result = FromPathSegment[TestColor].parse("Blue", "color").attempt.unsafeRunSync()
    assertEquals(result, Result.Success(TestColor.Blue))
  }

  test("path segment rejection reports the path source") {
    val result = FromPathSegment[TestColor].parse("Mauve", "color").attempt.unsafeRunSync()
    result match {
      case Result.Failure(err) =>
        assertEquals(err.source, ExtractionSource.Path)
        assertEquals(err.expected, Some("One of [Red, Green, Blue]"))
        assertEquals(err.actual, Some("Mauve"))
      case other => fail(s"Expected Failure, got $other")
    }
  }

  test("enum extraction is available under Option for optional query params") {
    val result = FromQueryParam[Option[TestColor]].parse("Red", "color").attempt.unsafeRunSync()
    assertEquals(result, Result.Success(Some(TestColor.Red)))
  }

  test("parameterized ADT enum is rejected at compile time") {
    val diagnostics = compileErrors("def f: Any = summon[FromQueryParam[TestMixed]]")
    assert(
      diagnostics.contains("Parameterized ADT enum cannot be extracted"),
      s"Expected parameterized-ADT diagnostic, got: $diagnostics"
    )
  }
}
