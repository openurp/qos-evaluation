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

import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

/** 课程评教统计：列表、详情、分析报告、教师历史（旧 CourseStatAction）。 */
class CourseStatWS extends JsonApiWS[CourseEvalStat] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = getQueryBuilder
    queryByDepart(query, "courseEvalStat.teachDepart.id")

    val datas = entityDao.search(query)
    val rows = datas map { stat => rowResource(stat, statRowAttrs(stat)) }
    listJson(rows, datas)
  }

  /** 课程评教统计详细信息：data[0] 概要，其后为问题明细分（CourseStatInfo.vue）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[CourseEvalStat], id)
      if (null != stat) {
        data.add(detailResource(stat))
        stat.questionStats.zipWithIndex foreach { case (questionStat, idx) =>
          val row = new JsonObject()
          row.add("id", questionStat.id.toString)
          row.add("type", "course-question-stats")
          row.add("seq", idx + 1)
          row.add("indicatorName",
            if (null == questionStat.question || null == questionStat.question.indicator) ""
            else questionStat.question.indicator.name)
          row.add("contents", if (null == questionStat.question) "" else questionStat.question.contents)
          row.add("score", questionStat.score)
          data.add(row)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 课程评教结果分析报告：data[0] 概要，其后为指标行（CourseStatReport.vue）。 */
  @response
  @mapping(value = "report", methods = "get")
  def reportData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[CourseEvalStat], id)
      if (null != stat) {
        data.add(detailResource(stat))
        stat.indicatorStats foreach { indicatorStat =>
          val row = new JsonObject()
          row.add("id", indicatorStat.id.toString)
          row.add("type", "course-indicator-stats")
          row.add("indicatorName", if (null == indicatorStat.indicator) "" else indicatorStat.indicator.name)
          row.add("indicatorDescription",
            if (null == indicatorStat.indicator || indicatorStat.indicator.remark.isEmpty) ""
            else indicatorStat.indicator.remark.get)
          row.add("score", indicatorStat.score)
          row.add("categoryRank", indicatorStat.categoryRank)
          row.add("gradeDescription",
            if (null == indicatorStat.grade) "" else indicatorStat.grade.description)
          data.add(row)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 教师个人的历史评级结果（旧 history()：按学期倒序）。 */
  @response
  @mapping(value = "history", methods = "get")
  def history(): Json = {
    val teacherId = getLong("teacher.id")
    if (teacherId.isEmpty) {
      return listJson(Iterable.empty, List.empty)
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "c")
    query.where("c.teacher.id = :teacherId", teacherId.get)
    query.orderBy("c.semester.beginOn desc")
    query.tailOrder("c.id")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas.zipWithIndex map { case (stat, idx) =>
      val attrs = statRowAttrs(stat)
      attrs.add("seq", idx + 1)
      val schoolYear = if (null == stat.semester || null == stat.semester.year) ""
      else stat.semester.year.name
      val semesterName = if (null == stat.semester) "" else stat.semester.name
      attrs.add("semesterYearName", (schoolYear + " " + semesterName).trim)
      rowResource(stat, attrs)
    }
    listJson(rows, datas)
  }

  private def statRowAttrs(stat: CourseEvalStat): JsonObject = {
    val attrs = new JsonObject()
    attrs.add("crn", stat.crn.getOrElse(""))
    attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
    attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
    attrs.add("teachDepartName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
    attrs.add("categoryName", if (null == stat.category) "" else stat.category.name)
    attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
    attrs.add("teacherId", if (null == stat.teacher) 0L else stat.teacher.id)
    attrs.add("score", stat.score)
    attrs.add("gradeName", if (null == stat.grade) "" else stat.grade.name)
    attrs.add("departRank", stat.departRank)
    attrs.add("schoolRank", stat.schoolRank)
    attrs.add("tickets", stat.tickets)
    attrs
  }

  /** 概要资源（info/report 的 data[0]，扁平嵌套供 pick(...) 读取）。 */
  private def detailResource(stat: CourseEvalStat): JsonObject = {
    val detail = new JsonObject()
    detail.add("id", stat.id.toString)
    detail.add("type", "course-eval-stats")
    detail.add("crn", stat.crn.getOrElse(""))
    val course = new JsonObject()
    course.add("name", if (null == stat.course) "" else stat.course.name)
    if (null != stat.course && null != stat.course.project && null != stat.course.project.school) {
      val project = new JsonObject()
      val school = new JsonObject()
      school.add("name", stat.course.project.school.name)
      project.add("school", school)
      course.add("project", project)
    }
    detail.add("course", course)
    val teachDepart = new JsonObject()
    teachDepart.add("name", if (null == stat.teachDepart) "" else stat.teachDepart.name)
    detail.add("teachDepart", teachDepart)
    val teacher = new JsonObject()
    teacher.add("name", if (null == stat.teacher) "" else stat.teacher.name)
    detail.add("teacher", teacher)
    val grade = new JsonObject()
    grade.add("name", if (null == stat.grade) "" else stat.grade.name)
    detail.add("grade", grade)
    val category = new JsonObject()
    category.add("name", if (null == stat.category) "" else stat.category.name)
    detail.add("category", category)
    val semester = new JsonObject()
    semester.add("schoolYear", if (null == stat.semester || null == stat.semester.year) "" else stat.semester.year.name)
    semester.add("name", if (null == stat.semester) "" else stat.semester.name)
    detail.add("semester", semester)
    detail.add("tickets", stat.tickets)
    detail.add("score", stat.score)
    detail.add("departRank", stat.departRank)
    detail.add("categoryRank", stat.categoryRank)
    detail.add("schoolRank", stat.schoolRank)
    detail
  }

  private def rowResource(stat: CourseEvalStat, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", stat.id.toString)
    resource.add("type", "course-eval-stats")
    resource.add("attributes", attrs)
    resource
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }

  private def listJson(rows: Iterable[JsonObject], datas: Seq[?]): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    datas match {
      case p: Page[?] =>
        val meta = new JsonObject()
        val page = new JsonObject()
        rs.add("meta", meta)
        meta.add("page", page)
        page.add("number", p.pageIndex)
        page.add("size", QueryHelper.pageLimit.pageSize)
        page.add("total", p.totalItems)
      case _ =>
    }
    rs
  }
}
