val common = Def.settings(
  scalaVersion := "3.9.0",
  crossScalaVersions += "2.13.18",
  dependencyOverrides ++= Seq(
    "org.typelevel" %% "cats-core" % "2.13.0",
    "org.apache.pekko" %% "pekko-actor" % "2.0.1",
  ),
)

val p1 = project.settings(
  common,
  libraryDependencies += "io.circe" %% "circe-core" % "0.14.17",
)

val p2 = project
  .settings(
    common
  )
  .dependsOn(p1)

val root = project
  .in(file("."))
  .aggregate(p1, p2)
  .settings(
    common,
    InputKey[Unit]("check") := {
      val actual = unusedDependencyOverrides.value
      val expect = Seq(UnusedDependencyOverridesLib("org.apache.pekko", s"pekko-actor_${scalaBinaryVersion.value}"))
      assert(actual == expect, s"${actual} != ${expect}")
    },
  )
