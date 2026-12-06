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

package org.xurp.qos.evaluation.web.ws.department

import org.beangle.commons.collection.Order
import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.edu.clazz.model.CourseTaker
import org.openurp.qos.evaluation.clazz.model.{DepartEvalStat, EvaluateResult, QuestionResult, QuestionnaireClazz}
import org.openurp.qos.evaluation.department.model.DepartEvaluate
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 院系评教检索（跨院系列表，按学期过滤）。 */
class DepartEvaluateSearchWS extends JsonApiWS[DepartEvaluate] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[DepartEvaluate], "departEvaluate")
    val semesterId = getInt("departEvaluate.semester.id").getOrElse {
      val semesterQuery = OqlBuilder.from(classOf[org.openurp.base.model.Semester], "semester")
        .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
      entityDao.search(semesterQuery).head.id
    }
    query.where("departEvaluate.semester.id = :sid", semesterId)
    populateConditions(query)
    query.orderBy(get(Order.OrderStr).getOrElse("departEvaluate.teacher.staff.code"))
    query.limit(QueryHelper.pageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { de =>
      val attrs = new JsonObject()
      val teacher = de.teacher
      attrs.add("staffCode", if (teacher == null || teacher.staff == null) "" else teacher.staff.code)
      attrs.add("teacherName", if (teacher == null) "" else teacher.name)
      attrs.add("gender", if (teacher == null || teacher.gender == null) "" else teacher.gender.name)
      attrs.add("department", if (de.department == null) "" else de.department.name)
      attrs.add("evaluateState", if (de.totalScore == null) "未评" else "已评")
      attrs.add("totalScore", de.totalScore)
      val r = new JsonObject()
      r.add("id", de.id.toString)
      r.add("type", "depart-evaluates")
      r.add("attributes", attrs)
      r
    }
    listJsonPaged(rows, datas)
  }

  override protected def configJsonApi(ctx: org.beangle.data.json.JsonAPI.Context): Unit = {
    ctx.include[DepartEvaluate]("id")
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
