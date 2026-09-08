package net.ghoula.melian.schema

import scala.annotation.StaticAnnotation

/** Describes a field or type for OpenAPI documentation. Read at compile time by the schema macro.
  */
final class description(val value: String) extends StaticAnnotation

/** Provides an example value for OpenAPI documentation. Read at compile time by the schema macro.
  */
final class example(val value: String) extends StaticAnnotation

/** Configures the JSON discriminator property name for OpenAPI 3.1 tagged unions (`oneOf`).
  *
  * Apply to an ADT enum or sealed trait to override the property that distinguishes variants on the
  * wire. When omitted, the schema generator defaults to `"_type"`, matching Sarati's
  * `SumDiscriminator.default` and arda_openapi's generated client dispatch.
  */
final class discriminator(val name: String = "_type") extends StaticAnnotation
