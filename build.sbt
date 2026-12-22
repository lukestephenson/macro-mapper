ThisBuild / scalaVersion := "3.3.8"

ThisBuild / scalacOptions ++= Seq(
)

inThisBuild(List(
  organization := "io.github.lukestephenson",
  homepage := Some(url("https://github.com/lukestephenson/macro-mapper")),
  // Alternatively License.Apache2 see https://github.com/sbt/librarymanagement/blob/develop/core/src/main/scala/sbt/librarymanagement/License.scala
  licenses := List("Apache-2.0" -> url("http://www.apache.org/licenses/LICENSE-2.0")),
  developers := List(
    Developer(
      "lukestpehenson",
      "Luke Stephenson",
      "luke.stephenson@gmail.com",
      url("https://github.com/lukestephenson")
    )
  )
))

ThisBuild / githubWorkflowJavaVersions := List(JavaSpec.temurin("17"), JavaSpec.temurin("25"))
ThisBuild / githubWorkflowJavaVersions += JavaSpec.temurin("17")

ThisBuild / githubWorkflowTargetTags ++= Seq("v*")
ThisBuild / githubWorkflowPublishTargetBranches :=
  Seq(
    RefPredicate.StartsWith(Ref.Tag("v")),
    RefPredicate.Equals(Ref.Branch("main"))
  )

ThisBuild / githubWorkflowBuildPostamble ++= Seq(
  WorkflowStep.Run(
    commands = List("mkdir -p macro-mapper-docs/target"),
    name = Some("Ensure docs target directory exists")
  )
)

ThisBuild / githubWorkflowPublish := Seq(
  WorkflowStep.Sbt(
    commands = List("ci-release"),
    name = Some("Publish project"),
    env = Map(
      "PGP_PASSPHRASE" -> "${{ secrets.PGP_PASSPHRASE }}",
      "PGP_SECRET" -> "${{ secrets.PGP_SECRET }}",
      "SONATYPE_PASSWORD" -> "${{ secrets.SONATYPE_PASSWORD }}",
      "SONATYPE_USERNAME" -> "${{ secrets.SONATYPE_USERNAME }}"
    )
  )
)

lazy val root = (project in file("."))
  .settings(
    name := "macro-mapper"
  )

libraryDependencies += "org.scalameta" %% "munit" % "1.3.6" % Test

lazy val checkReleaseVersion = taskKey[Unit](
  "Fails if the current version is a snapshot, to keep snapshots out of the published docs"
)

lazy val docs = project
  .in(file("macro-mapper-docs"))
  .dependsOn(root)
  .enablePlugins(MdocPlugin)
  .settings(
    mdocIn := file("docs"),
    mdocOut := file("target/docs-site"),
    mdocVariables := Map("VERSION" -> version.value),
    checkReleaseVersion := {
      val v = version.value
      if (v.endsWith("-SNAPSHOT"))
        sys.error(s"Refusing to generate docs with snapshot version $v — run from a clean v* tag checkout")
    },
    scalacOptions ~= (_.filterNot(_.startsWith("-W")).filterNot(_ == "-Xfatal-warnings")),
    publish / skip := true
  )
