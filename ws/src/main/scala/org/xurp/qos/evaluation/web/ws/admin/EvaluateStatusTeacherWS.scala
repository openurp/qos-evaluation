/*
 * Copyright (C) 2014, The OpenURP Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.xurp.qos.evaluation.web.ws.admin

import org.beangle.commons.json.{Json, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.security.Securities
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.Semester
import org.openurp.edu.clazz.model.{Clazz, CourseTaker}
import org.openurp.qos.evaluation.clazz.model.EvaluateResult
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.text.DecimalFormat
import java.time.LocalDate
import scala.util.Try

/** 教师评教回收情况（旧 EvaluateStatusTeacherAction：按当前登录教师的教学任务统计）。 */
class EvaluateStatusTeacherWS extends JsonApiWS[EvaluateResult] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    if (semesterId.isEmpty) {
      return listJson(Iterable.empty)
    }
    val sid = semesterId.get
    val semester = entityDao.get(classOf[Semester], sid)
    val teacherQuery = OqlBuilder.from(classOf[Teacher], "t")
    teacherQuery.where(":project in elements(t.projects) and t.staff.code = :code", getProject, Securities.user)
    val teacher = entityDao.search(teacherQuery).headOption.orNull
    if (null == teacher) {
      // 旧 forward("error.teacher.teaNo.needed")：非教师账号无数据
      return listJson(Iterable.empty)
    }
    val clazzQuery = OqlBuilder.from(classOf[Clazz], "clazz")
    clazzQuery.where("clazz.semester.id = :semesterId", sid)
    clazzQuery.join("clazz.teachers", "teacher")
    clazzQuery.where("teacher = :teacher", teacher)
    val clazzList = entityDao.search(clazzQuery)
    val rows = clazzList map { clazz =>
      val query = OqlBuilder.from[Long](classOf[CourseTaker].getName, "courseTake")
      query.select("count(*)")
      query.where("courseTake.clazz = :clazz", clazz)
      val countAll = entityDao.search(query).headOption.getOrElse(0L)

      // 旧代码 select("select count(*)") 为重复 select 的历史笔误，此处修正为 count(*)
      val resultQuery = OqlBuilder.from[Long](classOf[EvaluateResult].getName, "rs")
      resultQuery.select("count(*)")
      resultQuery.where("rs.clazz = :clazz", clazz)
      val haveFinish = entityDao.search(resultQuery).headOption.getOrElse(0L)

      var finishRate = ""
      if (countAll != 0L) {
        val df = new DecimalFormat("0.0")
        finishRate = df.format((haveFinish * 100 / countAll).toFloat) + "%"
      }
      val attrs = new JsonObject()
      attrs.add("departmentName", if (null == clazz.teachDepart) "" else clazz.teachDepart.name)
      attrs.add("crn", clazz.crn)
      attrs.add("courseCode", clazz.course.code)
      attrs.add("courseName", clazz.course.name)
      attrs.add("teachers", clazz.teachers.map(_.name).mkString(","))
      attrs.add("haveFinish", haveFinish)
      attrs.add("countAll", countAll)
      attrs.add("finishRate", finishRate)
      rowResource(clazz.id, "evaluate-status-stats", attrs)
    }
    val sorted = rows.sortBy(r => r.getObject("attributes").getString("courseCode"))
    listJson(sorted)
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[EvaluateResult]("id")
  }

  private def rowResource(id: Long, typ: String, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id.toString)
    resource.add("type", typ)
    resource.add("attributes", attrs)
    resource
  }

  private def listJson(rows: Iterable[JsonObject]): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    rs
  }

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def currentSemesterId: Option[Int] = {
    val query = OqlBuilder.from(classOf[Semester], "semester")
      .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
    entityDao.search(query).headOption.map(_.id)
  }
}
