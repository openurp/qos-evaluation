import org.openurp.parent.Dependencies.*
import org.openurp.parent.Settings.*

ThisBuild / organization := "org.xurp.qos"
ThisBuild / version := "0.1.0-SNAPSHOT"

ThisBuild / scmInfo := Some(
  ScmInfo(
    url("https://gitee.com/xurp/qos-evaluation"),
    "scm:git@gitee.com:xurp/qos-evaluation.git"
  )
)

ThisBuild / developers := List(
  Developer(
    id = "chaostone",
    name = "Tihua Duan",
    email = "duantihua@gmail.com",
    url = url("http://github.com/duantihua")
  )
)

ThisBuild / description := "XURP QoS Evaluation"
ThisBuild / homepage := Some(url("http://openurp.github.io/qos-evaluation/index.html"))

val apiVer = "1.6.1-SNAPSHOT"
val starterVer = "1.6.1-SNAPSHOT"
val baseVer = "0.4.92-SNAPSHOT"
val openurp_edu_api = "org.openurp.edu" % "openurp-edu-api" % apiVer
val openurp_qos_api = "org.openurp.qos" % "openurp-qos-api" % apiVer
val openurp_stater_web = "org.openurp.starter" % "openurp-starter-web" % starterVer
val openurp_base_tag = "org.openurp.base" % "openurp-base-tag" % baseVer

lazy val root = (project in file("."))
  .enablePlugins(WarPlugin, TomcatPlugin, MetaPlugin, ProxyPlugin)
  .settings(
    name := "xurp-qos-evaluation-webapp",
    common,
    libraryDependencies ++= Seq(beangle_transfer),
    libraryDependencies ++= Seq(openurp_edu_api, openurp_qos_api, beangle_ems_app, openurp_stater_web),
    libraryDependencies ++= Seq(openurp_stater_web, openurp_base_tag,beangle_webmvc)
  )
