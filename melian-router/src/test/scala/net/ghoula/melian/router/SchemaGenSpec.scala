package net.ghoula.melian.router

import munit.FunSuite

import net.ghoula.melian.schema.*
import net.ghoula.melian.schema.{description, discriminator}

enum GenStatus {
  case Active, Inactive
}

enum GenShape {
  case Circle(radius: Double)
  case Rectangle(width: Double, height: Double)
}

sealed trait GenPayment
case class GenCard(number: String) extends GenPayment
case class GenCash(amount: Double) extends GenPayment

@discriminator("kind")
@description("A discriminated shape")
enum GenTagged {
  case Small(size: Int)
  case Big(size: Int, label: String)
}

enum GenTree {
  case Node(children: List[GenTree])
  case Leaf
}

class SchemaGenSpec extends FunSuite {

  test("parameterless enum produces a string EnumSchema") {
    assertEquals(
      SchemaOf[GenStatus],
      TypeSchema.EnumSchema("GenStatus", Vector("Active", "Inactive"))
    )
  }

  test("ADT enum produces a tagged OneOfSchema with per-case ObjectSchema variants") {
    val schema = SchemaOf[GenShape]
    val expected = TypeSchema.OneOfSchema(
      "GenShape",
      Vector(
        TypeSchema.ObjectSchema(
          "Circle",
          Vector(
            FieldSchema("_type", TypeSchema.StringSchema, required = true),
            FieldSchema("radius", TypeSchema.DoubleSchema, required = true)
          )
        ),
        TypeSchema.ObjectSchema(
          "Rectangle",
          Vector(
            FieldSchema("_type", TypeSchema.StringSchema, required = true),
            FieldSchema("width", TypeSchema.DoubleSchema, required = true),
            FieldSchema("height", TypeSchema.DoubleSchema, required = true)
          )
        )
      ),
      Some("_type"),
      Map("Circle" -> "Circle", "Rectangle" -> "Rectangle")
    )
    assertEquals(schema, expected)
  }

  test("sealed trait hierarchy produces a tagged OneOfSchema over its case classes") {
    val schema = SchemaOf[GenPayment]
    val expected = TypeSchema.OneOfSchema(
      "GenPayment",
      Vector(
        TypeSchema.ObjectSchema(
          "GenCard",
          Vector(
            FieldSchema("_type", TypeSchema.StringSchema, required = true),
            FieldSchema("number", TypeSchema.StringSchema, required = true)
          )
        ),
        TypeSchema.ObjectSchema(
          "GenCash",
          Vector(
            FieldSchema("_type", TypeSchema.StringSchema, required = true),
            FieldSchema("amount", TypeSchema.DoubleSchema, required = true)
          )
        )
      ),
      Some("_type"),
      Map("GenCard" -> "GenCard", "GenCash" -> "GenCash")
    )
    assertEquals(schema, expected)
  }

  test("@discriminator and @description annotations configure the union") {
    val schema = SchemaOf[GenTagged]
    schema match {
      case oneOf: TypeSchema.OneOfSchema =>
        assertEquals(oneOf.discriminatorProperty, Some("kind"))
        assertEquals(oneOf.description, Some("A discriminated shape"))
        assert(oneOf.variants.forall {
          case TypeSchema.ObjectSchema(_, fields, _) =>
            fields.headOption.exists(f => f.name == "kind" && f.required)
          case _ => false
        })
        assertEquals(oneOf.mapping, Map("Small" -> "Small", "Big" -> "Big"))
      case other => fail(s"Expected OneOfSchema, got $other")
    }
  }

  test("recursive ADT cuts the cycle with a Ref") {
    val schema = SchemaOf[GenTree]
    schema match {
      case oneOf: TypeSchema.OneOfSchema =>
        assertEquals(oneOf.name, "GenTree")
        val node = oneOf.variants.collectFirst {
          case obj: TypeSchema.ObjectSchema if obj.name == "Node" => obj
        }.getOrElse(fail("Node variant missing"))
        val childrenField = node.fields.find(_.name == "children").getOrElse(fail("children field missing"))
        assertEquals(
          childrenField.schema,
          TypeSchema.ArraySchema(TypeSchema.Ref("GenTree"))
        )
      case other => fail(s"Expected OneOfSchema, got $other")
    }
  }

  test("anonymous union type produces an untagged inline OneOfSchema") {
    val schema = SchemaOf[Int | String]
    assertEquals(
      schema,
      TypeSchema.OneOfSchema(
        "",
        Vector(TypeSchema.IntSchema, TypeSchema.StringSchema),
        None,
        Map.empty
      )
    )
  }
}
