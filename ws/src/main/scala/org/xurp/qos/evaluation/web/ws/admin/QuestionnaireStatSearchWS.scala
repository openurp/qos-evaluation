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

import org.beangle.commons.collection.Order
import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 课程问卷管理-查询（旧 QuestionnaireStatSearchAction：含院系过滤）。 */
class QuestionnaireStatSearchWS extends JsonApiWS[CourseEvalStat] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "questionnaireStat")
    populateConditions(query)
    intParam("semester.id") foreach { id =>
      query.where("questionnaireStat.semester.id = :semesterId", id)
    }
    // 视图传非前缀参数 clazz.crn / clazz.teachDepart.id
    get("clazz.crn").filter(Strings.isNotBlank) foreach { crn =>
      query.where("questionnaireStat.crn = :crn", crn)
    }
    intParam("clazz.teachDepart.id") foreach { departId =>
      query.where("questionnaireStat.teachDepart.id = :departId", departId)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("questionnaireStat.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("teachDepartName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("validTickets", stat.tickets)
      attrs.add("score", stat.score)
      val resource = new JsonObject()
      resource.add("id", stat.id.toString)
      resource.add("type", "course-eval-stats")
      resource.add("attributes", attrs)
      resource
    }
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

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }
}
