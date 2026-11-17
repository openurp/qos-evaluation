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
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

/** 院系任务评教统计（旧 CourseStatSearchAction：仅已发布结果）。 */
class CourseStatSearchWS extends JsonApiWS[CourseEvalStat] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = getQueryBuilder
    queryByDepart(query, "courseEvalStat.teachDepart.id")
    query.where("courseEvalStat.publishStatus >= 1")

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("categoryName", if (null == stat.category) "" else stat.category.name)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("gradeName", if (null == stat.grade) "" else stat.grade.name)
      attrs.add("departRank", stat.departRank)
      // 视图 quirk：该页“全校排名”列的 colKey 为 categoryRank（分类排名）
      attrs.add("categoryRank", stat.categoryRank)
      attrs.add("tickets", stat.tickets)
      val resource = new JsonObject()
      resource.add("id", stat.id.toString)
      resource.add("type", "course-eval-stats")
      resource.add("attributes", attrs)
      resource
    }
    listJson(rows, datas)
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
