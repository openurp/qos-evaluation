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
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{action, mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.Semester
import org.openurp.base.std.model.Student
import org.openurp.edu.clazz.model.{Clazz, CourseTaker}
import org.openurp.qos.evaluation.clazz.model.Feedback
import org.openurp.starter.web.support.StudentWSSupport

import java.time.{Instant, LocalDate, LocalDateTime, ZoneId}
import java.time.format.DateTimeFormatter
import scala.collection.mutable.ListBuffer
import scala.util.Try

/** 学生文字评教 WS（actionName=/student/{studentId}/feedbacks，移植旧 student FeedbackAction）。 */
@action("feedbacks")
class FeedbackWS extends StudentWSSupport {

  private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  /** 待评文字评教列表（FeedbackIndex.vue）。 */
  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val std = currentStudent
    if (null == std) return pageDoc(Seq.empty)
    val semester = currentSemester
    val rows = ListBuffer.empty[JsonObject]
    if (null != semester) {
      val clazzs = getStdClazzs(std, semester).filter(_.teachers.nonEmpty)
      val evaluatedSet = getEvaluatedKeys(std, semester)
      clazzs.sortBy(_.crn) foreach { clazz =>
        clazz.teachers foreach { teacher =>
          val evaluated = evaluatedSet.contains(clazz.crn + "_" + teacher.id)
          rows += clazzRow(clazz, teacher, evaluated)
        }
      }
    }
    pageDoc(rows.toSeq)
  }

  /** 文字评教详情（FeedbackLoadTextEvaluate.vue GET，data[0] 顶层扁平）。 */
  @response
  @mapping(value = "load-text-evaluate", methods = "get")
  def loadTextEvaluate(): Json = {
    get("evaluateId") match {
      case None => emptyDoc
      case Some(evaluateId) =>
        val ids = evaluateId.split(",")
        if (ids.isEmpty || ids(0).trim.isEmpty) {
          emptyDoc
        } else {
          val clazz = entityDao.get(classOf[Clazz], ids(0).trim.toLong)
          if (null == clazz) {
            error(400, "找不到该课程!")
          } else {
            val teacher =
              if (ids.length > 1 && ids(1).trim.nonEmpty) entityDao.get(classOf[Teacher], ids(1).trim.toLong)
              else clazz.teachers.headOption.orNull
            if (null == teacher) {
              error(400, "该课程没有指定任课教师!")
            } else {
              textEvaluateDoc(clazz, teacher)
            }
          }
        }
    }
  }

  /** 保存文字评教（FeedbackLoadTextEvaluate.vue postForm：clazz.id/teacherId/textOpinion）。 */
  @response
  @mapping(value = "load-text-evaluate", methods = "post")
  def saveTextEvaluate(): JsonObject = {
    try {
      val clazzId = getLong("clazz.id") match {
        case Some(id) => id
        case None => return message("缺少课程参数")
      }
      val teacherId = getLong("teacherId") match {
        case Some(id) => id
        case None => return message("缺少教师参数")
      }
      val textOpinion = get("textOpinion").getOrElse("")
      if (null != textOpinion && textOpinion.trim.nonEmpty) {
        val std = currentStudent
        if (null == std) return message("找不到学生信息")
        val clazz = entityDao.get(classOf[Clazz], clazzId)
        val teacher = entityDao.get(classOf[Teacher], teacherId)
        if (null == clazz || null == teacher) {
          return message("找不到该课程或教师!")
        }
        val feedback = new Feedback()
        feedback.std = std
        feedback.semester = clazz.semester
        feedback.crn = clazz.crn
        feedback.course = clazz.course
        feedback.teacher = teacher
        feedback.teachDepart = clazz.teachDepart
        feedback.contents = textOpinion
        feedback.updatedAt = Instant.now
        feedback.grade = "--"
        entityDao.saveOrUpdate(feedback)
      }
      message("保存成功")
    } catch {
      case e: Exception =>
        e.printStackTrace()
        message("保存失败")
    }
  }

  /** 评教回复列表（FeedbackRemsgList.vue，rows 为 JSON:API 资源）。 */
  @response
  @mapping(value = "remsg-list", methods = "get")
  def remsgList(): Json = {
    val std = currentStudent
    if (null == std) return pageDoc(Seq.empty)
    val semester = currentSemester
    val rows = ListBuffer.empty[JsonObject]
    if (null != semester) {
      val query = OqlBuilder.from(classOf[Feedback], "feedback")
      query.where("feedback.std = :std", std)
      query.where("feedback.semester = :semester", semester)
      query.orderBy("feedback.updatedAt desc")
      val feedbacks = entityDao.search(query)
      feedbacks foreach { fb =>
        val attrs = new JsonObject()
        attrs.add("teacherName", if (null == fb.teacher) "" else fb.teacher.name)
        attrs.add("courseName", if (null == fb.course) "" else fb.course.name)
        val depart = new JsonObject()
        if (null != fb.teachDepart) depart.add("name", fb.teachDepart.name)
        attrs.add("teachDepart", depart)
        val reply = new JsonObject()
        reply.add("createdAt", formatTime(fb.updatedAt))
        reply.add("contents", fb.contents)
        attrs.add("remessages", List(reply))
        rows += resource(fb.id, "feedbacks", attrs)
      }
    }
    pageDoc(rows.toSeq)
  }

  /** data[0]：课程/教师/历史意见顶层扁平。 */
  private def textEvaluateDoc(clazz: Clazz, teacher: Teacher): Json = {
    val std = currentStudent
    val res = new JsonObject()
    res.add("id", clazz.id.toString)
    res.add("type", "feedback-evaluations")
    val clazzJson = new JsonObject()
    clazzJson.add("id", clazz.id.toString)
    val course = new JsonObject()
    if (null != clazz.course) {
      course.add("code", clazz.course.code)
      course.add("name", clazz.course.name)
    }
    clazzJson.add("course", course)
    res.add("clazz", clazzJson)
    val teacherJson = new JsonObject()
    teacherJson.add("id", teacher.id.toString)
    teacherJson.add("name", teacher.name)
    val user = new JsonObject()
    user.add("name", teacher.name)
    teacherJson.add("user", user)
    res.add("teacher", teacherJson)
    res.add("teacherName", teacher.name)
    res.add("evaluateByTeacher", true)

    val query = OqlBuilder.from(classOf[Feedback], "feedback")
    query.where("feedback.std = :student", std)
    query.where("feedback.crn = :crn", clazz.crn)
    query.where("feedback.teacher = :teacher", teacher)
    query.orderBy("feedback.updatedAt desc")
    val feedbacks = entityDao.search(query)
    val histories = new JsonArray()
    feedbacks foreach { fb =>
      val item = new JsonObject()
      item.add("id", fb.id.toString)
      item.add("content", fb.contents)
      item.add("contents", fb.contents)
      item.add("evaluateAt", formatTime(fb.updatedAt))
      item.add("createdAt", formatTime(fb.updatedAt))
      histories.add(item)
    }
    res.add("textEvaluations", histories)
    res.add("histories", histories)
    val doc = new JsonObject()
    val data = new JsonArray()
    data.add(res)
    doc.add("data", data)
    doc
  }

  /** 已评教 key 集合：crn_teacherId（移植旧 getClazzIdAndTeacherIdOfResult，按 crn 匹配当前模型）。 */
  private def getEvaluatedKeys(student: org.openurp.base.std.model.Student, semester: Semester): Set[String] = {
    val query = OqlBuilder.from(classOf[Feedback], "fb")
    query.where("fb.std = :student", student)
    query.where("fb.semester = :semester", semester)
    entityDao.search(query).map(fb => fb.crn + "_" + (if (null == fb.teacher) "0" else fb.teacher.id)).toSet
  }

  /** 学生教学任务课程，移植旧 getStdClazzs。 */
  private def getStdClazzs(student: org.openurp.base.std.model.Student, semester: Semester): Seq[Clazz] = {
    val query = OqlBuilder.from[Clazz](classOf[CourseTaker].getName, "taker")
    query.select("distinct taker.clazz.id")
    query.where("taker.std = :std", student)
    query.where("taker.semester = :semester", semester)
    val clazzIds = entityDao.search(query)
    if (clazzIds.isEmpty) Seq.empty
    else {
      val entityquery = OqlBuilder.from(classOf[Clazz], "clazz").where("clazz.id in (:clazzIds)", clazzIds)
      entityDao.search(entityquery)
    }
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

  private def clazzRow(clazz: Clazz, teacher: Teacher, evaluated: Boolean): JsonObject = {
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
    val tj = new JsonObject()
    tj.add("id", teacher.id)
    tj.add("name", teacher.name)
    val user = new JsonObject()
    user.add("name", teacher.name)
    tj.add("user", user)
    attrs.add("teachers", List(tj))
    attrs.add("teacherName", teacher.name)
    attrs.add("evaluated", evaluated)
    resource(clazz.id, "feedbacks", attrs)
  }

  private def formatTime(instant: Instant): String = {
    if (null == instant) "" else LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(timeFormatter)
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

  private def emptyDoc: Json = {
    val doc = new JsonObject()
    doc.add("data", new JsonArray())
    doc
  }

  protected def message(msg: String): JsonObject = {
    val r = new JsonObject()
    val meta = new JsonObject()
    r.add("meta", meta)
    meta.add("message", msg)
    r
  }

  /** 非学生会话下 StudentWSSupport.getStudent 会抛异常，这里降级为空数据。 */
  private def currentStudent: Student = Try(getStudent).toOption.orNull
}
