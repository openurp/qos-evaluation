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
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.{Department, Semester}
import org.openurp.edu.clazz.model.{Clazz, CourseTaker}
import org.openurp.qos.evaluation.clazz.model.EvaluateResult
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.text.DecimalFormat
import java.time.LocalDate
import scala.util.Try

/** 评教情况统计：按院系（searchSchool）或按教学任务（searchDep）查看回收率。 */
class EvaluateStatusStatWS extends JsonApiWS[EvaluateResult] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val departmentId = intParam("department.id").getOrElse(0)
    val clazzNo = get("clazz.crn").getOrElse("")
    val courseCode = get("course.code").getOrElse("")
    val courseName = get("course.name").getOrElse("")
    val teacherName = get("teacher.name").getOrElse("")
    val rows =
      if (semesterId.isEmpty) {
        Iterable.empty[JsonObject]
      } else if (departmentId == 0 && Strings.isBlank(clazzNo) && Strings.isBlank(courseCode) &&
        Strings.isBlank(courseName) && Strings.isBlank(teacherName)) {
        schoolRows(semesterId.get)
      } else {
        depRows(semesterId.get, departmentId, clazzNo, courseCode, courseName, teacherName)
      }
    listJson(rows)
  }

  /** 按开课院系查看回收率（旧 searchSchool）。 */
  private def schoolRows(semesterId: Int): Iterable[JsonObject] = {
    val semester = entityDao.get(classOf[Semester], semesterId)
    val departQuery = OqlBuilder.from(classOf[Department], "department")
    departQuery.where("department.teaching = :teaching", true)
    val rows = entityDao.search(departQuery) map { department =>
      var countAll = 0L
      var stdAll = 0L
      var haveFinish = 0L
      var stdFinish = 0L
      val query = OqlBuilder.from[Array[Any]](classOf[CourseTaker].getName, "courseTake")
      query.select("count(*), count(distinct courseTake.std)")
      query.where("courseTake.clazz.semester = :semester", semester)
      query.where("courseTake.clazz.teachDepart = :manageDepartment", department)
      entityDao.search(query) foreach { list =>
        countAll = list(0).asInstanceOf[Number].longValue()
        stdAll = list(1).asInstanceOf[Number].longValue()
      }
      val resultQuery = OqlBuilder.from[Array[Any]](classOf[EvaluateResult].getName, "rs")
      resultQuery.select("count(*), count(distinct rs.student)")
      resultQuery.where("rs.clazz.semester = :semester", semester)
      resultQuery.where("rs.clazz.teachDepart = :manageDepartment", department)
      entityDao.search(resultQuery) foreach { list =>
        haveFinish = list(0).asInstanceOf[Number].longValue()
        stdFinish = list(1).asInstanceOf[Number].longValue()
      }
      var finishRate = ""
      var stdRate = ""
      if (countAll != 0L) {
        val df = new DecimalFormat("0.0")
        finishRate = df.format((haveFinish * 100 / countAll).toFloat) + "%"
        // 旧代码在 stdAll=0 时整数除法会抛异常，此处按空值兜底
        if (stdAll != 0L) {
          stdRate = df.format((stdFinish * 100 / stdAll).toFloat) + "%"
        }
      }
      val attrs = new JsonObject()
      attrs.add("departmentName", department.name)
      attrs.add("haveFinish", haveFinish)
      attrs.add("countAll", countAll)
      attrs.add("finishRate", finishRate)
      attrs.add("stdFinish", stdFinish)
      attrs.add("stdAll", stdAll)
      attrs.add("stdRate", stdRate)
      rowResource(department.id.toLong, "evaluate-status-stats", attrs)
    }
    // 旧逻辑只保留有总评人次的院系
    rows.filter(r => r.getObject("attributes").getInt("countAll", 0) != 0)
  }

  /** 按教学任务查看回收率（旧 searchDep）。 */
  private def depRows(semesterId: Int, departmentId: Int, clazzNo: String, courseCode: String,
                      courseName: String, teacherName: String): Iterable[JsonObject] = {
    val semester = entityDao.get(classOf[Semester], semesterId)
    val clazzQuery = OqlBuilder.from(classOf[Clazz], "clazz")
    clazzQuery.where("clazz.semester = :semester", semester)
    if (departmentId != 0) {
      clazzQuery.where("clazz.teachDepart.id = :depIds", departmentId)
    }
    if (Strings.isNotBlank(clazzNo)) {
      clazzQuery.where("clazz.crn = :clazzNo", clazzNo)
    }
    if (Strings.isNotBlank(courseCode)) {
      clazzQuery.where("clazz.course.code = :courseCode", courseCode)
    }
    if (Strings.isNotBlank(courseName)) {
      clazzQuery.where("clazz.course.name like :courseName", "%" + courseName + "%")
    }
    if (Strings.isNotBlank(teacherName)) {
      clazzQuery.join("clazz.teachers", "teacher")
      clazzQuery.where("teacher.name like :teacherName", "%" + teacherName + "%")
    }
    val clazzList = entityDao.search(clazzQuery)
    clazzList flatMap { clazz =>
      val query = OqlBuilder.from[Long](classOf[CourseTaker].getName, "courseTake")
      query.select("count(*)")
      query.where("courseTake.clazz = :clazz", clazz)
      val countAll = entityDao.search(query).headOption.getOrElse(0L)

      val resultQuery = OqlBuilder.from[Array[Any]](classOf[EvaluateResult].getName, "rs")
      resultQuery.select("count(*), count(distinct rs.student)")
      resultQuery.where("rs.clazz = :clazz", clazz)
      var haveFinish = 0L
      var stdFinish = 0L
      entityDao.search(resultQuery) foreach { list =>
        haveFinish = list(0).asInstanceOf[Number].longValue()
        stdFinish = list(1).asInstanceOf[Number].longValue()
      }
      var finishRate = ""
      if (countAll != 0L) {
        val df = new DecimalFormat("0.0")
        finishRate = df.format((haveFinish * 100 / countAll).toFloat) + "%"
      }
      if (finishRate != "") {
        val attrs = new JsonObject()
        attrs.add("departmentName", if (null == clazz.teachDepart) "" else clazz.teachDepart.name)
        attrs.add("haveFinish", haveFinish)
        attrs.add("countAll", countAll)
        attrs.add("finishRate", finishRate)
        attrs.add("stdFinish", stdFinish)
        // 旧 searchDep 未统计总评人数/人数完成率，保持 0 与空
        attrs.add("stdAll", 0L)
        attrs.add("stdRate", "")
        attrs.add("crn", clazz.crn)
        attrs.add("courseCode", clazz.course.code)
        attrs.add("courseName", clazz.course.name)
        attrs.add("teacherName", clazz.teachers.map(_.name).mkString(","))
        Some(rowResource(clazz.id, "evaluate-status-stats", attrs))
      } else {
        None
      }
    }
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
