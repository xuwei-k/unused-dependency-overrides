import ReleaseTransformations.*

val sbt1 = "1.13.2"
val sbt2 = scala_version_from_sbt_version.ScalaVersionFromSbtVersion.sbtVersionFromProjectBuildProperties
val Scala3 = scala_version_from_sbt_version.ScalaVersionFromSbtVersion(sbt2)
val Scala212 = scala_version_from_sbt_version.ScalaVersionFromSbtVersion(sbt1)

val core = projectMatrix
  .enablePlugins(SbtPlugin)
  .defaultAxes(VirtualAxis.jvm)
  .jvmPlatform(
    scalaVersions = Seq(Scala212, Scala3)
  )
  .settings(
    pluginCrossBuild / sbtVersion := {
      scalaBinaryVersion.value match {
        case "2.12" =>
          sbt1
        case "3" =>
          sbt2
      }
    },
    scriptedLaunchOpts += s"-Dproject.version=${version.value}",
    scriptedBufferLog := false,
    organization := "com.github.xuwei-k",
    homepage := Some(uri("https://github.com/xuwei-k/unused-dependency-overrides")),
    pomExtra := (
      <developers>
        <developer>
          <id>xuwei-k</id>
          <name>Kenji Yoshida</name>
          <url>https://github.com/xuwei-k</url>
        </developer>
      </developers>
      <scm>
        <url>git@github.com:xuwei-k/unused-dependency-overrides.git</url>
        <connection>scm:git:git@github.com:xuwei-k/unused-dependency-overrides.git</connection>
      </scm>
    ),
    addSbtPlugin("com.github.sbt" % "sbt2-compat" % "0.2.0"),
    publishConfiguration := {
      val javaVersion = System.getProperty("java.specification.version")
      val expect = "17"
      if (javaVersion != expect)
        throw new RuntimeException(s"Cancelling publish, please use JDK ${expect}")
      publishConfiguration.value
    },
    name := "unused-dependency-overrides",
    scalacOptions ++= {
      scalaBinaryVersion.value match {
        case "2.12" =>
          Seq(
            "-release:8",
          )
        case "3" =>
          Nil
      }
    },
    scalacOptions ++= List(
      "-unchecked",
      "-deprecation",
    ),
    publishTo := (if (isSnapshot.value) None else localStaging.value),
    licenses += License.MIT,
  )

val root = rootProject.autoAggregate.settings(
  publish / skip := true,
  releaseProcess := Seq[ReleaseStep](
    checkSnapshotDependencies,
    inquireVersions,
    runClean,
    setReleaseVersion,
    commitReleaseVersion,
    tagRelease,
    releaseStepCommandAndRemaining("publishSigned"),
    releaseStepCommandAndRemaining("sonaRelease"),
    setNextVersion,
    commitNextVersion,
    pushChanges
  )
)
