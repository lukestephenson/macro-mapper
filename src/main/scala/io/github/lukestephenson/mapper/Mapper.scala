package io.github.lukestephenson.mapper

import io.github.lukestephenson.mapper.sourcecode.SourceLocation

import scala.util.Try

trait Mapper[T, S] { outer =>
  def map(value: T)(using sourceLocation: SourceLocation): Either[Error, S]

  def translate[B](f: S => B): Mapper[T, B] = new Mapper[T, B] {
    def map(value: T)(using sourceLocation: SourceLocation): Either[Error, B] =
      outer.map(value).map(f)
  }

  def translateTry[B](f: S => Try[B]): Mapper[T, B] = new Mapper[T, B] {
    def map(value: T)(using sourceLocation: SourceLocation): Either[Error, B] =
      outer.map(value).flatMap { s =>
        f(s).toEither.left.map(t => Error(t.getMessage, List(sourceLocation)))
      }
  }
}

object Mapper {
  def from[T, S](f: T => S): Mapper[T, S] = idMapper[T].translate(f)

  def fromTry[T, S](f: T => Try[S]): Mapper[T, S] = idMapper[T].translateTry(f)

  given idMapper[A]: Mapper[A, A] with {
    def map(value: A)(using sourceLocation: SourceLocation): Either[Error, A] = Right(value)
  }

  given optionMapper[T, S](using mapper: Mapper[T, S]): Mapper[Option[T], S] with {
    def map(value: Option[T])(using sourceLocation: SourceLocation): Either[Error, S] = value match {
      case Some(v) => mapper.map(v).left.map(error => error.copy(path = sourceLocation :: error.path))
      case None => Left(Error("Optional value was not present.", List(sourceLocation)))
    }
  }

  given listMapper[T, S](using mapper: Mapper[T, S]): Mapper[List[T], List[S]] with {
    def map(value: List[T])(using sourceLocation: SourceLocation): Either[Error, List[S]] = {
      val result = value.foldLeft[(Int, Either[Error, List[S]])]((0, Right(List.empty))) { case ((index, acc), v) =>
        val result = acc match {
          case Left(error) => Left(error)
          case Right(list) =>
            val indexedSourceLocation = sourceLocation.withIndex(index)
            mapper.map(v)(using indexedSourceLocation).fold(error => Left(error), mapped => Right(mapped :: list))
        }
        (index + 1, result)
      }

      // Drop the index, reverse the list
      result._2.map(_.reverse)
    }
  }

  extension [T](inline value: T) {
    inline def as[S](using mapper: Mapper[T, S]): Either[Error, S] = {
      given SourceLocation = SourceLocation(value)

      mapper.map(value)
    }
  }

  extension [T](result: Either[Error, T]) {
    def inBranch(branch: String)(using sourceLocation: SourceLocation): Either[Error, T] =
      result.left.map(_.prependPath(sourceLocation.withBranch(branch)))
  }
}
