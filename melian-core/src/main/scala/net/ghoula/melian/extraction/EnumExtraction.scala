package net.ghoula.melian.extraction

import scala.deriving.Mirror
import scala.quoted.*

import net.ghoula.eru.Eru
import net.ghoula.melian.{ExtractionError, ExtractionSource}

/** Compile-time derivation of enum extraction for query parameters and path segments.
  *
  * Expands `Mirror.SumOf` into an unrolled string comparison over the case labels, so binding
  * `Query["status", Status]` or `Path[Status]` costs no runtime reflection: one `==` per case,
  * fail-fast on the first mismatch. A parameterized ADT enum (cases carrying fields) is rejected at
  * the expansion site with a compile error — a bare string wire value cannot carry case payloads;
  * such types belong in JSON bodies as tagged `oneOf` unions.
  */
private[extraction] object EnumExtraction {

  /** Macro expansion behind [[FromQueryParam.derivedEnumQuery]]. */
  def fromQueryParamImpl[E: Type, Elems <: Tuple: Type, Labels <: Tuple: Type](
    @annotation.unused m: Expr[Mirror.SumOf[E]]
  )(using Quotes): Expr[FromQueryParam[E]] =
    '{
      new FromQueryParam[E] {
        def parse(value: String, paramName: String): Eru[ExtractionError, E] =
          ${ parseChain[E, Elems, Labels]('value, 'paramName, '{ ExtractionSource.Query }) }
      }
    }

  /** Macro expansion behind [[FromPathSegment.derivedEnumPath]]. */
  def fromPathSegmentImpl[E: Type, Elems <: Tuple: Type, Labels <: Tuple: Type](
    @annotation.unused m: Expr[Mirror.SumOf[E]]
  )(using Quotes): Expr[FromPathSegment[E]] =
    '{
      new FromPathSegment[E] {
        def parse(segment: String, paramName: String): Eru[ExtractionError, E] =
          ${ parseChain[E, Elems, Labels]('segment, 'paramName, '{ ExtractionSource.Path }) }
      }
    }

  /** The unrolled match: one equality test per case label, each success constructing the case value
    * through its compile-time `ValueOf`, the terminal branch reporting every accepted label
    * alongside the offending value.
    */
  private def parseChain[E: Type, Elems <: Tuple: Type, Labels <: Tuple: Type](
    value: Expr[String],
    paramName: Expr[String],
    source: Expr[ExtractionSource]
  )(using Quotes): Expr[Eru[ExtractionError, E]] = {
    import quotes.reflect.*

    val labels = labelsOf[Labels]
    val elemTypes = typesOf[Elems]

    if labels.length != elemTypes.length then
      report.errorAndAbort(s"Mismatched label and elem counts for ${TypeRepr.of[E].show}")

    val cases: List[(String, Expr[E])] = labels.zip(elemTypes).map { case (label, caseTpe) =>
      val sym = caseTpe.typeSymbol
      val fieldNames = if sym.isClassDef then sym.caseFields.map(_.name) else Nil
      if fieldNames.nonEmpty then
        report.errorAndAbort(
          "Parameterized ADT enum cannot be extracted from a query or path parameter: " +
            s"case '${TypeRepr.of[E].show}.${sym.name}' carries fields (${fieldNames.mkString(", ")}). " +
            "Only parameterless enum cases can be bound from a bare string."
        )
      caseTpe.asType match {
        case '[ct] =>
          val vo = Expr
            .summon[ValueOf[ct]]
            .getOrElse(
              report.errorAndAbort(
                s"Cannot construct enum case ${TypeRepr.of[E].show}.${sym.name}: no ValueOf instance found."
              )
            )
          val caseValue = '{ $vo.value }.asExprOf[E]
          (label, caseValue)
      }
    }

    val expected = s"One of [${labels.mkString(", ")}]"

    def chain(idx: Int): Expr[Eru[ExtractionError, E]] =
      if idx >= cases.length then {
        '{
          Eru.fail(
            ExtractionError(
              $source,
              $paramName,
              "invalid enum value",
              Some(${ Expr(expected) }),
              Some($value)
            )
          )
        }
      } else {
        val (label, caseValue) = cases(idx)
        '{
          if $value == ${ Expr(label) } then Eru.succeed($caseValue)
          else ${ chain(idx + 1) }
        }
      }

    chain(0)
  }

  private def labelsOf[Labels <: Tuple: Type](using q: Quotes): List[String] = {
    import quotes.reflect.*
    def extract[L <: Tuple: Type]: List[String] = Type.of[L] match {
      case '[EmptyTuple] => Nil
      case '[label *: rest] =>
        TypeRepr.of[label] match {
          case ConstantType(StringConstant(s)) => s :: extract[rest]
          case other =>
            report.errorAndAbort(s"Expected string literal enum case label, found ${other.show}")
        }
    }
    extract[Labels]
  }

  private def typesOf[Types <: Tuple: Type](using q: Quotes): List[q.reflect.TypeRepr] = {
    import quotes.reflect.*
    def extract[T <: Tuple: Type]: List[TypeRepr] = Type.of[T] match {
      case '[EmptyTuple] => Nil
      case '[h *: t] => TypeRepr.of[h] :: extract[t]
    }
    extract[Types]
  }
}
