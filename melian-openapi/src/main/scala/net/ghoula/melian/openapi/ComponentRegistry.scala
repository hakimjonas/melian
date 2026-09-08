package net.ghoula.melian.openapi

import net.ghoula.melian.schema.*

/** Deduplicates named schemas from route metadata into a components registry.
  *
  * Walks all OperationSchema instances, collects named object schemas and named tagged unions
  * (`OneOfSchema`), and deduplicates by name. Anonymous unions carry an empty name and stay inline,
  * but their variants are still collected so the `$ref`s they render resolve. This is the only
  * runtime work; the type information was fully resolved at compile time.
  */
final case class ComponentRegistry(schemas: Map[String, TypeSchema])

object ComponentRegistry {

  val empty: ComponentRegistry = ComponentRegistry(Map.empty)

  def from(operations: Vector[OperationSchema]): ComponentRegistry = {
    val collected = scala.collection.mutable.Map[String, TypeSchema]()

    def collect(schema: TypeSchema): Unit = schema match {
      case obj: TypeSchema.ObjectSchema =>
        collected.put(obj.name, obj)
        obj.fields.foreach(f => collect(f.schema))
      case oneOf: TypeSchema.OneOfSchema =>
        if oneOf.name.nonEmpty then collected.put(oneOf.name, oneOf): Unit
        oneOf.variants.foreach(collect)
      case TypeSchema.ArraySchema(items) => collect(items)
      case TypeSchema.OptionalSchema(inner) => collect(inner)
      case _ => ()
    }

    operations.foreach { op =>
      op.parameters.foreach(p => collect(p.schema))
      op.requestBody.foreach(collect)
      op.responseBody.foreach(collect)
    }

    ComponentRegistry(collected.toMap)
  }
}
