package unused_dependency_overrides

import sbt.*
import sbt.Def
import sbt.Keys.*
import sbtcompat.PluginCompat
import sbtcompat.PluginCompat.*

object UnusedDependencyOverrides extends AutoPlugin {
  override def trigger: PluginTrigger = allRequirements

  object autoImport {
    @transient
    val unusedDependencyOverridesExternalDependencyModuleIds = taskKey[Seq[UnusedDependencyOverridesLib]]("")
    @transient
    val unusedDependencyOverrides = taskKey[Seq[UnusedDependencyOverridesLib]]("")
    @transient
    val unusedDependencyOverridesWarn = taskKey[Unit]("")
    @transient
    val unusedDependencyOverridesError = taskKey[Unit]("")
    val unusedDependencyOverridesFilter = settingKey[UnusedDependencyOverridesLib => Boolean]("")
    val unusedDependencyOverridesOverrideValue = settingKey[Seq[UnusedDependencyOverridesLib]]("")

    final case class UnusedDependencyOverridesLib(groupId: String, artifactId: String) {
      override def toString = s"${groupId}:${artifactId}"
    }

    object UnusedDependencyOverridesLib {
      def of(moduleId: ModuleID, scalaBinaryV: String, scalaV: String): UnusedDependencyOverridesLib = {
        moduleId.crossVersion match {
          case _: CrossVersion.Binary =>
            UnusedDependencyOverridesLib(moduleId.organization, s"${moduleId.name}_${scalaBinaryV}")
          case _: CrossVersion.Full =>
            UnusedDependencyOverridesLib(moduleId.organization, s"${moduleId.name}_${scalaV}")
          case _ =>
            UnusedDependencyOverridesLib(moduleId.organization, moduleId.name)
        }
      }

      implicit val ordering: Ordering[UnusedDependencyOverridesLib] =
        Ordering.by(x => (x.groupId, x.artifactId))
    }
  }

  import autoImport.*

  private val getModuleIds: Def.Initialize[Task[Seq[UnusedDependencyOverridesLib]]] =
    Def.taskDyn {
      val extracted = Project.extract(state.value)
      val currentBuildUri = extracted.currentRef.build
      extracted.structure.units
        .apply(currentBuildUri)
        .defined
        .values
        .toList
        .filter(_.autoPlugins.contains(UnusedDependencyOverrides))
        .map(p => LocalProject(p.id) / unusedDependencyOverridesExternalDependencyModuleIds)
        .join
        .map(_.flatten)
    }

  private val allOverrides: Def.Initialize[Task[Seq[UnusedDependencyOverridesLib]]] =
    Def.taskDyn {
      val extracted = Project.extract(state.value)
      extracted.structure.units
        .apply(extracted.currentRef.build)
        .defined
        .values
        .toSeq
        .filter(_.autoPlugins.contains(UnusedDependencyOverrides))
        .map(p => LocalProject(p.id) / unusedDependencyOverridesOverrideValue)
        .join
        .map(_.flatten)
    }

  override def buildSettings: Seq[Def.Setting[?]] = Seq(
    unusedDependencyOverridesFilter := Function.const(true),
    unusedDependencyOverridesWarn := {
      val unused = unusedDependencyOverrides.value
      val log = streams.value.log
      if (unused.nonEmpty) {
        log.warn(
          unused.mkString("Unused dependencyOverrides\n", "\n", "\n")
        )
      } else {
        log.info("No unused dependencyOverrides")
      }
    },
    unusedDependencyOverridesError := {
      val unused = unusedDependencyOverrides.value
      val log = streams.value.log
      if (unused.nonEmpty) {
        throw new MessageOnlyException(
          unused.mkString("Unused dependencyOverrides\n", "\n", "\n")
        )
      } else {
        log.info("No unused dependencyOverrides")
      }
    },
    unusedDependencyOverrides := {
      val filter = unusedDependencyOverridesFilter.value
      val allLibs = getModuleIds.value.toSet
      val overrides = allOverrides.value.distinct.filter(filter).sorted
      overrides.filterNot(allLibs)
    }
  )

  override def projectSettings: Seq[Def.Setting[?]] =
    Def.settings(
      unusedDependencyOverridesOverrideValue := dependencyOverrides.value
        .map(x => UnusedDependencyOverridesLib.of(x, scalaBinaryVersion.value, scalaVersion.value)),
      unusedDependencyOverridesExternalDependencyModuleIds := {
        def f(x: Keys.Classpath): Seq[UnusedDependencyOverridesLib] = x
          .flatMap(_.metadata.get(PluginCompat.moduleIDStr))
          .map(PluginCompat.parseModuleIDStrAttribute)
          .map(UnusedDependencyOverridesLib.of(_, scalaBinaryVersion.value, scalaVersion.value))

        Seq(
          f((Compile / externalDependencyClasspath).value),
          f((Runtime / externalDependencyClasspath).value),
          f((Test / externalDependencyClasspath).value)
        ).flatten
      }
    )
}
