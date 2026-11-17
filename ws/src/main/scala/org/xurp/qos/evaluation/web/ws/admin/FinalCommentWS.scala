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
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.qos.evaluation.clazz.model.FinalComment
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.format.DateTimeFormatter
import java.time.{Instant, LocalDateTime, ZoneId}

/** 期末文字评价列表（旧 FinalCommentAction：按数据权限院系过滤）。 */
class FinalCommentWS extends JsonApiWS[FinalComment] with ProjectSupport {

  private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = getQueryBuilder
    queryByDepart(query, "finalComment.teachDepart")

    val datas = entityDao.search(query)
    val rows = datas map { finalComment =>
      val attrs = new JsonObject()
      attrs.add("crn", if (null == finalComment.crn) "" else finalComment.crn)
      attrs.add("courseCode", if (null == finalComment.course) "" else finalComment.course.code)
      attrs.add("courseName", if (null == finalComment.course) "" else finalComment.course.name)
      attrs.add("teacherName", if (null == finalComment.teacher) "" else finalComment.teacher.name)
      attrs.add("contents", if (null == finalComment.contents) "" else finalComment.contents)
      attrs.add("studentName", if (null == finalComment.std) "" else finalComment.std.name)
      attrs.add("updatedAt", formatInstant(finalComment.updatedAt))
      rowResource(finalComment.id, "final-comments", attrs)
    }
    listJson(rows, datas)
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[FinalComment]("id")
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
