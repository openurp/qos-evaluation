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

package org.xurp.qos.evaluation.web.ws.publik

import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import scala.util.Try

/** 公开课程评教统计（SPEC：GET /public/course-stats.jsonapi）。 */
class CourseStatsWS extends JsonApiWS[CourseEvalStat] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "courseEvalStat")
    query.where("courseEvalStat.publishStatus = 2")
    // 视图过滤参数（courseEvalStat.* 前缀与旧 FTL 一致）
    get("courseEvalStat.crn").filter(Strings.isNotBlank) foreach { crn =>
      query.where("courseEvalStat.crn = :crn", crn)
    }
    get("courseEvalStat.course.code").filter(Strings.isNotBlank) foreach { code =>
      query.where("courseEvalStat.course.code = :code", code)
    }
    get("courseEvalStat.course.name").filter(Strings.isNotBlank) foreach { name =>
      query.where("courseEvalStat.course.name like :name", s"%$name%")
    }
    get("courseEvalStat.teacher.name").filter(Strings.isNotBlank) foreach { t =>
      query.where("courseEvalStat.teacher.name like :tname", s"%$t%")
    }
    get("courseEvalStat.category.id").filter(Strings.isNotBlank) foreach { id =>
      query.where("courseEvalStat.category.id = :catId", id.toLong)
    }
    get("courseEvalStat.grade.id").filter(Strings.isNotBlank) foreach { id =>
      query.where("courseEvalStat.grade.id = :gradeId", id.toLong)
    }
    query.orderBy("courseEvalStat.crn")
    query.limit(QueryHelper.pageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("crn", stat.crn.getOrElse(""))
      val course = new JsonObject()
      if (null != stat.course) {
        course.add("code", stat.course.code)
        course.add("name", stat.course.name)
      } else {
        course.add("code", "")
        course.add("name", "")
      }
      attrs.add("course", course)
      val depart = new JsonObject()
      depart.add("name", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      attrs.add("teachDepart", depart)
      val category = new JsonObject()
      category.add("name", if (null == stat.category) "" else stat.category.name)
      attrs.add("category", category)
      val grade = new JsonObject()
      grade.add("name", if (null == stat.grade) "" else stat.grade.name)
      attrs.add("grade", grade)
      attrs.add("score", stat.score)
      rowResource(stat.id, attrs)
    }
    listJsonPaged(rows, datas)
  }

  override protected def configJsonApi(ctx: org.beangle.data.json.JsonAPI.Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }

  private def rowResource(id: Long, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id.toString)
    resource.add("type", "course-eval-stats")
    resource.add("attributes", attrs)
    resource
  }

  private def listJsonPaged(rows: Iterable[JsonObject], datas: Seq[?]): JsonObject = {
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
