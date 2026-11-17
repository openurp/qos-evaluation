import org.openurp.parent.Dependencies.*
import org.openurp.parent.Settings.*

organization := "org.xurp.qos"
version := "0.1.0-SNAPSHOT"

scmInfo := Some(
  ScmInfo(
    uri("https://gitee.com/xurp/qos-evaluation"),
    "scm:git@gitee.com:xurp/qos-evaluation.git"
  )
)

developers := List(
  Developer(
    id = "chaostone",
    name = "Tihua Duan",
    email = "duantihua@gmail.com",
    url = uri("http://github.com/duantihua")
  )
)

description := "XURP QoS Evaluation"
homepage := Some(uri("http://openurp.github.io/qos-evaluation/index.html"))

val apiVer = "1.6.2"
val baseVer = "0.4.93"
val openurp_edu_api = "org.openurp.edu" % "openurp-edu-api" % apiVer
val openurp_qos_api = "org.openurp.qos" % "openurp-qos-api" % apiVer
val openurp_stater_web = "org.openurp.starter" % "openurp-starter-web" % apiVer
val openurp_base_tag = "org.openurp.base" % "openurp-base-tag" % baseVer

lazy val root = (project in file("."))
  .settings(common,
    publish / skip := true
  )
  .aggregate(ws)

lazy val ws = (project in file("ws"))
  .enablePlugins(WarPlugin, TomcatPlugin, MetaPlugin, ProxyPlugin)
  .settings(
    name := "xurp-qos-evaluation-ws",
    common,
    libraryDependencies ++= Seq(beangle_transfer),
    libraryDependencies ++= Seq(openurp_edu_api, openurp_qos_api, beangle_ems_app, openurp_stater_web),
    libraryDependencies ++= Seq(openurp_stater_web, openurp_base_tag, beangle_webmvc)
  )
