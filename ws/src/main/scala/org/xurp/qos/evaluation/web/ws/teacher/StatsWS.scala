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

import scala.collection.mutable.ListBuffer

/** 教师评教统计 WS（GET /teacher/stats.jsonapi，聚合移植旧 teacher CourseAction.index）。 */
class StatsWS extends TeacherWSSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val me = getTeacher
    if (null == me) {
      pageDoc(ListBuffer.empty[JsonObject].toSeq, 0, 0)
    } else {
      val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
      query.where("stat.teacher = :me", me)
      query.where("stat.publishStatus >= 1")
      query.orderBy("stat.crn")
      val stats = entityDao.search(query)
      val feedbackCounts = countComments(me)
      val rows = stats.map { stat =>
        statRow(stat, feedbackCounts.getOrElse(commentKey(stat), java.lang.Long.valueOf(0L)))
      }
      val feedbackTotal = feedbackCounts.values.map(_.longValue).sum
      pageDoc(rows, stats.size, feedbackTotal)
    }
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

  private def statRow(stat: CourseEvalStat, feedbackCount: Number): JsonObject = {
    val attrs = new JsonObject()
    attrs.add("crn", stat.crn.getOrElse(""))
    val semester = new JsonObject()
    semester.add("id", stat.semester.id.toString)
    semester.add("name", stat.semester.name)
    semester.add("schoolYear", stat.semester.schoolYear)
    attrs.add("semester", semester)
    val course = new JsonObject()
    if (null != stat.course) {
      course.add("code", stat.course.code)
      course.add("name", stat.course.name)
    }
    attrs.add("course", course)
    val depart = new JsonObject()
    if (null != stat.teachDepart) {
      depart.add("name", stat.teachDepart.name)
      stat.teachDepart.shortName.foreach(depart.add("shortName", _))
    }
    attrs.add("teachDepart", depart)
    val category = new JsonObject()
    if (null != stat.category) category.add("name", stat.category.name)
    attrs.add("category", category)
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
    resource(stat.id, "stats", attrs)
  }

  private def resource(id: Long, typ: String, attrs: JsonObject): JsonObject = {
    val r = new JsonObject()
    r.add("id", id.toString)
    r.add("type", typ)
    r.add("attributes", attrs)
    r
  }

  /** 列表文档：内存分页（page[number]/page[size]），带 meta.page 与 meta.summary。 */
  private def pageDoc(rows: Seq[JsonObject], courseCount: Int, feedbackTotal: Long): JsonObject = {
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
    val summary = new JsonObject()
    summary.add("courseCount", courseCount)
    summary.add("feedbackTotal", feedbackTotal.toInt)
    meta.add("summary", summary)
    rs.add("meta", meta)
    rs
  }
}
