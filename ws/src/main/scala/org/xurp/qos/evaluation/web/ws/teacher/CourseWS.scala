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

package org.xurp.qos.evaluation.web.ws.teacher

import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.qos.evaluation.clazz.model.{CourseEvalStat, FinalComment}
import org.openurp.starter.web.support.TeacherWSSupport

import java.time.{Instant, LocalDateTime, ZoneId}
import java.time.format.DateTimeFormatter
import scala.collection.mutable.ListBuffer

/** 教师课程评教 WS：列表/详情/评语/报告（移植旧 teacher CourseAction）。 */
class CourseWS extends TeacherWSSupport {

  private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  /** 期末课程评教列表（CourseIndex.vue）。 */
  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val me = getTeacher
    if (null == me) {
      pageDoc(ListBuffer.empty[JsonObject].toSeq)
    } else {
      val stats = searchStats(me)
      val feedbackCounts = countComments(me)
      pageDoc(stats.map(stat => statRow(stat, feedbackCounts.getOrElse(commentKey(stat), java.lang.Long.valueOf(0L)))))
    }
  }

  /** 问题明细（CourseInfo.vue GET /teacher/course/info.jsonapi?id=，data[0] 顶层扁平）。 */
  @response
  @mapping(value = "info", methods = "get")
  def info(): Json = {
    val stat = loadOwnedStat()
    val res = new JsonObject()
    res.add("id", stat.id.toString)
    res.add("type", "course-eval-stats")
    res.add("crn", stat.crn.getOrElse(""))
    res.add("course", courseJson(stat))
    res.add("teachDepart", departJson(stat))
    res.add("teacher", teacherJson(stat.teacher))
    res.add("tickets", stat.tickets)
    res.add("score", stat.score)
    val questionStats = new JsonArray()
    stat.questionStats.sortBy(qs => if (null == qs.question) 0 else qs.question.priority) foreach { qs =>
      val item = new JsonObject()
      item.add("id", qs.id.toString)
      val question = new JsonObject()
      if (null != qs.question) {
        question.add("id", qs.question.id.toString)
        question.add("contents", qs.question.contents)
        if (null != qs.question.indicator) {
          val indicator = new JsonObject()
          indicator.add("id", qs.question.indicator.id.toString)
          indicator.add("name", qs.question.indicator.name)
          question.add("indicator", indicator)
        }
      }
      item.add("question", question)
      item.add("score", qs.score)
      questionStats.add(item)
    }
    res.add("questionStats", questionStats)
    wrap(res)
  }

  /** 学生反馈评语（CourseComments.vue GET /teacher/course/comments.jsonapi?id=）。 */
  @response
  @mapping(value = "comments", methods = "get")
  def comments(): Json = {
    val stat = loadStat()
    if (null == stat) {
      error(404, "找不到统计记录")
    } else {
      val me = getTeacher
      if (null == me) {
        error(404, "找不到统计记录")
      } else {
      val query = OqlBuilder.from(classOf[FinalComment], "fb")
      query.where("fb.semester = :semester", stat.semester)
      query.where("fb.teacher = :teacher", me)
      stat.crn foreach { crn => query.where("fb.crn = :crn", crn) }
      val list = entityDao.search(query)
      val res = new JsonObject()
      res.add("crn", stat.crn.getOrElse(""))
      res.add("course", courseJson(stat))
      res.add("teacher", teacherJson(stat.teacher))
      val arr = new JsonArray()
      list foreach { fb =>
        val item = new JsonObject()
        item.add("id", fb.id.toString)
        item.add("contents", fb.contents)
        item.add("grade", fb.grade)
        item.add("updatedAt", formatTime(fb.updatedAt))
        arr.add(item)
      }
      res.add("comments", arr)
      wrap(res)
      }
    }
  }

  /** 分析报告（CourseReport.vue GET /teacher/course/report.jsonapi?id=，data[0] 顶层扁平）。 */
  @response
  @mapping(value = "report", methods = "get")
  def report(): Json = {
    val stat = loadOwnedStat()
    val res = new JsonObject()
    res.add("id", stat.id.toString)
    res.add("type", "course-eval-stats")
    res.add("crn", stat.crn.getOrElse(""))
    val semester = new JsonObject()
    semester.add("id", stat.semester.id.toString)
    semester.add("name", stat.semester.name)
    semester.add("schoolYear", stat.semester.schoolYear)
    res.add("semester", semester)
    val course = courseJson(stat)
    if (null != stat.course && null != stat.course.project && null != stat.course.project.school) {
      val project = new JsonObject()
      val school = new JsonObject()
      school.add("name", stat.course.project.school.name)
      project.add("school", school)
      course.add("project", project)
    }
    res.add("course", course)
    res.add("teacher", teacherJson(stat.teacher))
    res.add("tickets", stat.tickets)
    res.add("score", stat.score)
    if (null != stat.grade) {
      val grade = new JsonObject()
      grade.add("name", stat.grade.name)
      grade.add("description", stat.grade.description)
      res.add("grade", grade)
      res.add("gradeName", stat.grade.name)
    }
    res.add("departRank", stat.departRank)
    res.add("categoryRank", stat.categoryRank)
    res.add("schoolRank", stat.schoolRank)
    val indicatorStats = new JsonArray()
    stat.indicatorStats.sortBy(is => if (null == is.indicator) "" else is.indicator.code) foreach { is =>
      val item = new JsonObject()
      item.add("id", is.id.toString)
      val indicator = new JsonObject()
      if (null != is.indicator) {
        indicator.add("id", is.indicator.id.toString)
        indicator.add("name", is.indicator.name)
        indicator.add("code", is.indicator.code)
      }
      item.add("indicator", indicator)
      item.add("score", is.score)
      item.add("categoryRank", is.categoryRank)
      if (null != is.grade) {
        val grade = new JsonObject()
        grade.add("name", is.grade.name)
        grade.add("description", is.grade.description)
        item.add("grade", grade)
      }
      indicatorStats.add(item)
    }
    res.add("indicatorStats", indicatorStats)
    wrap(res)
  }

  /** 我的已发布评教统计，按课程序号排序（移植旧 index 查询）。 */
  private def searchStats(me: Teacher): Seq[CourseEvalStat] = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.teacher = :me", me)
    query.where("stat.publishStatus >= 1")
    query.orderBy("stat.crn")
    entityDao.search(query)
  }

  /** 期末文字评教数：按学期+课程序号分组（移植旧 index 的 feedbackCounts）。 */
  private def countComments(me: Teacher): Map[String, Number] = {
    val fbQuery = OqlBuilder.from[Array[Any]](classOf[FinalComment].getName, "fb")
    fbQuery.where("fb.teacher = :teacher", me)
    fbQuery.select("fb.semester.id, fb.crn, count(*)")
    fbQuery.groupBy("fb.semester.id, fb.crn")
    val feedbackCounts = entityDao.search(fbQuery)
    feedbackCounts.map(x => x(0).toString + "_" + x(1).toString -> x(2).asInstanceOf[Number]).toMap
  }

  private def commentKey(stat: CourseEvalStat): String = {
    stat.semester.id.toString + "_" + stat.crn.getOrElse("")
  }

  /** 按 id 载入统计并校验归属（移植旧 info 的 NotFound 判定）。 */
  private def loadOwnedStat(): CourseEvalStat = {
    val stat = loadStat()
    val me = getTeacher
    if (null == stat || null == me || stat.teacher != me || stat.publishStatus < 1) {
      error(404, "找不到统计记录")
    } else {
      stat
    }
  }

  private def loadStat(): CourseEvalStat = {
    val id = getLong("id").orElse(getLong("statId"))
    id match {
      case Some(sid) => entityDao.get(classOf[CourseEvalStat], sid)
      case None => null
    }
  }

  private def statRow(stat: CourseEvalStat, feedbackCount: Number): JsonObject = {
    val attrs = new JsonObject()
    attrs.add("crn", stat.crn.getOrElse(""))
    val semester = new JsonObject()
    semester.add("id", stat.semester.id.toString)
    semester.add("name", stat.semester.name)
    semester.add("schoolYear", stat.semester.schoolYear)
    attrs.add("semester", semester)
    attrs.add("course", courseJson(stat))
    attrs.add("teachDepart", departJson(stat))
    attrs.add("category", categoryJson(stat))
    if (null != stat.grade) {
      val grade = new JsonObject()
      grade.add("name", stat.grade.name)
      grade.add("description", stat.grade.description)
      attrs.add("grade", grade)
      attrs.add("gradeName", stat.grade.name)
    }
    attrs.add("departRank", stat.departRank)
    attrs.add("categoryRank", stat.categoryRank)
    attrs.add("schoolRank", stat.schoolRank)
    attrs.add("tickets", stat.tickets)
    attrs.add("score", stat.score)
    attrs.add("feedbackCount", feedbackCount)
    if (null != stat.teacher) attrs.add("teacherName", stat.teacher.name)
    resource(stat.id, "course-eval-stats", attrs)
  }

  private def courseJson(stat: CourseEvalStat): JsonObject = {
    val course = new JsonObject()
    if (null != stat.course) {
      course.add("id", stat.course.id.toString)
      course.add("code", stat.course.code)
      course.add("name", stat.course.name)
    }
    course
  }

  private def departJson(stat: CourseEvalStat): JsonObject = {
    val depart = new JsonObject()
    if (null != stat.teachDepart) {
      depart.add("name", stat.teachDepart.name)
      stat.teachDepart.shortName.foreach(depart.add("shortName", _))
    }
    depart
  }

  private def categoryJson(stat: CourseEvalStat): JsonObject = {
    val category = new JsonObject()
    if (null != stat.category) category.add("name", stat.category.name)
    category
  }

  private def teacherJson(teacher: Teacher): JsonObject = {
    val tj = new JsonObject()
    if (null != teacher) {
      tj.add("id", teacher.id.toString)
      tj.add("name", teacher.name)
    }
    tj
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

  private def wrap(res: JsonObject): Json = {
    val doc = new JsonObject()
    val data = new JsonArray()
    data.add(res)
    doc.add("data", data)
    doc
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
