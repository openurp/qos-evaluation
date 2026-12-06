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

package org.xurp.qos.evaluation.web.ws.student

import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.Semester
import org.openurp.base.std.model.Student
import org.openurp.edu.clazz.model.{Clazz, CourseTaker}
import org.openurp.qos.evaluation.clazz.model.{EvaluateResult, QuestionnaireClazz}
import org.openurp.starter.web.support.StudentWSSupport

import java.time.LocalDate
import scala.collection.mutable.ListBuffer
import scala.util.Try

/** 学生课程问卷 WS：待评课程列表（移植旧 student CourseAction.search）。 */
class CoursesWS extends StudentWSSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val std = currentStudent
    if (null == std) return pageDoc(Seq.empty)
    val semester = currentSemester
    val rows = ListBuffer.empty[JsonObject]
    if (null != semester) {
      val clazzList = getStdClazzs(std, semester)
      var questionnaireClazzs = Seq.empty[QuestionnaireClazz]
      if (clazzList.nonEmpty) {
        val query = OqlBuilder.from(classOf[QuestionnaireClazz], "questionnaireClazz")
        query.where("questionnaireClazz.clazz in (:clazzList)", clazzList)
        query.orderBy("questionnaireClazz.clazz.crn")
        questionnaireClazzs = entityDao.search(query)
      }
      val evaluateMap = getClazzIdAndTeacherIdOfResult(std, semester)
      questionnaireClazzs foreach { questionnaireClazz =>
        val clazz = questionnaireClazz.clazz
        if (questionnaireClazz.evaluateByTeacher) {
          clazz.teachers foreach { teacher =>
            rows += clazzRow(clazz, List(teacher), evaluateMap.contains(resultKey(clazz, teacher)))
          }
        } else {
          val evaluated =
            clazz.teachers.nonEmpty && clazz.teachers.forall(t => evaluateMap.contains(resultKey(clazz, t)))
          rows += clazzRow(clazz, clazz.teachers.toList, evaluated)
        }
      }
    }
    pageDoc(rows.toSeq)
  }

  /** 非学生会话下 StudentWSSupport.getStudent 会抛异常，这里降级为空数据。 */
  private def currentStudent: Student = Try(getStudent).toOption.orNull

  /** 已评教集合：key 为 clazzId_teacherId（教师为空记 0），移植旧 getClazzIdAndTeacherIdOfResult。 */
  private def getClazzIdAndTeacherIdOfResult(student: org.openurp.base.std.model.Student, semester: Semester): collection.Map[String, String] = {
    val query = OqlBuilder.from(classOf[EvaluateResult], "evaluateResult")
    query.where("evaluateResult.student = :student", student)
    query.where("evaluateResult.clazz.semester = :semester", semester)
    entityDao.search(query).map { obj =>
      (obj.clazz.id.toString + "_" + (if (null == obj.teacher) "0" else obj.teacher.id.toString), "1")
    }.toMap
  }

  private def resultKey(clazz: Clazz, teacher: Teacher): String = {
    clazz.id.toString + "_" + (if (null == teacher) "0" else teacher.id.toString)
  }

  /** 学生教学任务课程，移植旧 getStdClazzs。 */
  private def getStdClazzs(student: org.openurp.base.std.model.Student, semester: Semester): Seq[Clazz] = {
    val query = OqlBuilder.from[Clazz](classOf[CourseTaker].getName, "courseTaker")
    query.select("courseTaker.clazz")
    query.where("courseTaker.std = :std", student)
    query.where("courseTaker.semester = :semester", semester)
    entityDao.search(query)
  }

  /** 当前学期：优先 semester.id 参数，否则取包含今天的学期，最后回退最近开学的学期。 */
  private def currentSemester: Semester = {
    getInt("semester.id") match {
      case Some(id) => entityDao.get(classOf[Semester], id)
      case None =>
        val query = OqlBuilder.from(classOf[Semester], "semester")
        query.where(":now between semester.beginOn and semester.endOn", LocalDate.now)
        val semesters = entityDao.search(query)
        if (semesters.nonEmpty) semesters.head
        else {
          val latest = OqlBuilder.from(classOf[Semester], "semester").orderBy("semester.beginOn desc")
          val all = entityDao.search(latest)
          if (all.nonEmpty) all.head else null
        }
    }
  }

  /** 一条待评记录（JSON:API 资源，属性扁平供 unwrapResource 展开）。 */
  private def clazzRow(clazz: Clazz, teachers: Seq[Teacher], evaluated: Boolean): JsonObject = {
    val attrs = new JsonObject()
    attrs.add("crn", clazz.crn)
    val course = new JsonObject()
    if (null != clazz.course) {
      course.add("code", clazz.course.code)
      course.add("name", clazz.course.name)
    }
    attrs.add("course", course)
    val depart = new JsonObject()
    if (null != clazz.teachDepart) depart.add("name", clazz.teachDepart.name)
    attrs.add("teachDepart", depart)
    val courseType = new JsonObject()
    if (null != clazz.courseType) courseType.add("name", clazz.courseType.name)
    attrs.add("courseType", courseType)
    attrs.add("teachers", teachers.map(teacherJson))
    attrs.add("teacherName", teachers.map(t => if (null == t) "" else t.name).mkString("、"))
    attrs.add("evaluated", evaluated)
    resource(clazz.id, "courses", attrs)
  }

  private def teacherJson(teacher: Teacher): JsonObject = {
    val tj = new JsonObject()
    tj.add("id", teacher.id)
    tj.add("name", teacher.name)
    val user = new JsonObject()
    user.add("name", teacher.name)
    tj.add("user", user)
    tj
  }

  private def resource(id: Long, typ: String, attrs: JsonObject): JsonObject = {
    val r = new JsonObject()
    r.add("id", id.toString)
    r.add("type", typ)
    r.add("attributes", attrs)
    r
  }

  /** 列表文档：内存分页（page[number]/page[size]），带 meta.page。 */
  private def pageDoc(rows: Seq[JsonObject]): JsonObject = {
    val pageIndex = QueryHelper.pageIndex
    val pageSize = QueryHelper.pageSize
    val total = rows.size
    val from = (pageIndex - 1) * pageSize
    val pageRows = if (from >= total) Seq.empty[JsonObject] else rows.slice(from, from + pageSize)
    val data = new JsonArray()
    pageRows.foreach(data.add)
    val rs = new JsonObject()
    rs.add("data", data)
    val meta = new JsonObject()
    val page = new JsonObject()
    page.add("number", pageIndex)
    page.add("size", pageSize)
    page.add("total", total)
    meta.add("page", page)
    rs.add("meta", meta)
    rs
  }
}
