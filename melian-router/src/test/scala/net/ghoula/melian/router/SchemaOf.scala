package net.ghoula.melian.router

import scala.quoted.*

import net.ghoula.melian.schema.TypeSchema

/** Test-only facade over [[SchemaGen.typeSchema]]: expands a type into its `TypeSchema` at compile
  * time so macro tests can assert on the generated descriptors directly.
  */
object SchemaOf {

  inline def apply[A]: TypeSchema = ${ impl[A] }

  def impl[A: Type](using Quotes): Expr[TypeSchema] = SchemaGen.typeSchema[A]
}
