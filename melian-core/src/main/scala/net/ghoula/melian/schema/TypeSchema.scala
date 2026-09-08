package net.ghoula.melian.schema

import scala.language.strictEquality

/** Compile-time type descriptors for OpenAPI schema generation.
  *
  * The macro produces these from TypeRepr/Mirror at compile time. The runtime only deduplicates
  * into a components registry and serializes to JSON, with zero reflection.
  */
enum TypeSchema derives CanEqual {
  case StringSchema
  case IntSchema
  case LongSchema
  case DoubleSchema
  case BooleanSchema
  case UuidSchema
  case ObjectSchema(name: String, fields: Vector[FieldSchema], description: Option[String] = None)
  case ArraySchema(items: TypeSchema)
  case OptionalSchema(inner: TypeSchema)
  case EnumSchema(name: String, values: Vector[String])

  /** A tagged or untagged union: ADT enums and sealed hierarchies emit one variant per case plus a
    * `caseLabel -> variantName` mapping; anonymous `A | B` unions emit an empty name, no
    * discriminator, and inline (often primitive) variants.
    */
  case OneOfSchema(
    name: String,
    variants: Vector[TypeSchema],
    discriminatorProperty: Option[String] = Some("_type"),
    mapping: Map[String, String] = Map.empty,
    description: Option[String] = None
  )

  case Ref(name: String)
  case EventStreamSchema
  case UnitSchema
}

final case class FieldSchema(
  name: String,
  schema: TypeSchema,
  required: Boolean,
  description: Option[String] = None,
  example: Option[String] = None
) derives CanEqual
