package io.github.lukestephenson.mapper

import io.github.lukestephenson.mapper.Mapper.{as, inBranch}
import io.github.lukestephenson.mapper.sourcecode.SourceLocation

class AdtMapperTest extends munit.FunSuite {

  enum ExampleSourceAdt {
    case Empty
    case SourceLong(value: Long)
    case SourceString(value: String)
  }

  enum ExampleTargetAdt {
    case TargetLong(value: Long)
    case TargetString(value: String)
  }

  implicit val adtMapper: Mapper[ExampleSourceAdt, ExampleTargetAdt] = new Mapper[ExampleSourceAdt, ExampleTargetAdt] {
    def map(value: ExampleSourceAdt)(using sourceLocation: SourceLocation): Either[Error, ExampleTargetAdt] = {
      import ExampleSourceAdt.*
      import ExampleTargetAdt.*
      value match {
        case Empty => Left(Error("Empty", List(sourceLocation)))
        case SourceLong(value) => Right(TargetLong(value))
        case SourceString(value) => Right(TargetString(value))
      }
    }
  }

  test("maps adts") {
    val source = List(ExampleSourceAdt.SourceLong(2), ExampleSourceAdt.SourceString("hello"))

    val result = source.as[List[ExampleTargetAdt]]
    assertEquals(result, Right(List(ExampleTargetAdt.TargetLong(2), ExampleTargetAdt.TargetString("hello"))))
  }

  test("withBranch produces expected format") {
    val location = SourceLocation.explicit("value.resource")
    assertEquals(location.withBranch("Iam"), SourceLocation.explicit("value.resource/Iam"))
  }

  test("withBranch composes with withIndex") {
    val location = SourceLocation.explicit("items")
    assertEquals(location.withIndex(2).withBranch("Custom"), SourceLocation.explicit("items[2]/Custom"))
  }

  test("inBranch prepends branch-annotated location to error path") {
    given SourceLocation = SourceLocation.explicit("value.resource")
    val innerError: Either[Error, String] = Left(Error("parse failure", List(SourceLocation.explicit("connectionString"))))
    val result = innerError.inBranch("Iam")
    assertEquals(
      result,
      Left(Error("parse failure", List(SourceLocation.explicit("value.resource/Iam"), SourceLocation.explicit("connectionString"))))
    )
  }

  test("inBranch does not modify successful results") {
    given SourceLocation = SourceLocation.explicit("value.resource")
    val success: Either[Error, String] = Right("ok")
    assertEquals(success.inBranch("Iam"), Right("ok"))
  }
}
