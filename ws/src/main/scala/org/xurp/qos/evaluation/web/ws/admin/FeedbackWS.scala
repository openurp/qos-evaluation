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
import org.beangle.commons.json.{Json, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.beangle.webmvc.view.View
import org.openurp.base.model.Project
import org.openurp.qos.evaluation.clazz.model.Feedback
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.{ExcelExportSupport, JsonApiWS}

import java.time.format.DateTimeFormatter
import java.time.{Instant, LocalDateTime, ZoneId}

/** 过程文字评价列表（旧 FeedbackAction：按可见院系过滤）。 */
class FeedbackWS extends JsonApiWS[Feedback] with ProjectSupport with ExcelExportSupport {

  private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    given project: Project = getProject
    val query = getQueryBuilder
    query.where("feedback.teachDepart in(:departs)", getDeparts)

    val datas = entityDao.search(query)
    val rows = datas map { feedback =>
      val attrs = new JsonObject()
      attrs.add("crn", if (null == feedback.crn) "" else feedback.crn)
      attrs.add("courseCode", if (null == feedback.course) "" else feedback.course.code)
      attrs.add("courseName", if (null == feedback.course) "" else feedback.course.name)
      attrs.add("teacherName", if (null == feedback.teacher) "" else feedback.teacher.name)
      attrs.add("contents", if (null == feedback.contents) "" else feedback.contents)
      attrs.add("studentName", if (null == feedback.std) "" else feedback.std.name)
      attrs.add("updatedAt", formatInstant(feedback.updatedAt))
      rowResource(feedback.id, "feedbacks", attrs)
    }
    listJson(rows, datas)
  }

  /** 过程文字评教导出（旧 feedback/list 的 action.exportData）。 */
  @mapping(value = "export", methods = "post")
  def exportData(): View = {
    given project: Project = getProject
    val query = OqlBuilder.from(classOf[Feedback], "feedback")
    populateConditions(query)
    query.where("feedback.teachDepart in(:departs)", getDeparts)
    query.tailOrder("feedback.id")
    val datas = entityDao.search(query)
    val titles = Seq[Any]("课程序号", "课程代码", "课程名称", "教师工号", "教师姓名", "内容", "学号", "学生姓名")
    val rows = datas.map { feedback =>
      Seq[Any](
        if (null == feedback.crn) "" else feedback.crn,
        if (null == feedback.course) "" else feedback.course.code,
        if (null == feedback.course) "" else feedback.course.name,
        if (null == feedback.teacher || null == feedback.teacher.staff) "" else feedback.teacher.staff.code,
        if (null == feedback.teacher) "" else feedback.teacher.name,
        if (null == feedback.contents) "" else feedback.contents,
        if (null == feedback.std) "" else feedback.std.code,
        if (null == feedback.std) "" else feedback.std.name)
    }
    excelView("课程文字评教.xlsx", "课程文字评教", titles, rows)
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[Feedback]("id")
  }

  private def formatInstant(instant: Instant): String = {
    if (null == instant) "" else LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(dateTimeFormatter)
  }

  private def rowResource(id: Long, typ: String, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id.toString)
    resource.add("type", typ)
    resource.add("attributes", attrs)
    resource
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
