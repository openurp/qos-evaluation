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
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.Department
import org.openurp.base.model.Semester
import org.openurp.qos.evaluation.clazz.model.Feedback
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 查询文字评教（旧 TextEvaluationSearchAction；TextEvaluation 实体已由 Feedback 取代）。 */
class TextEvaluationSearchWS extends JsonApiWS[Feedback] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val query = OqlBuilder.from(classOf[Feedback], "textEvaluation")
    populateConditions(query)
    semesterId foreach { id => query.where("textEvaluation.semester.id = :semesterId", id) }
    // 旧参数 textEvaluation.clazz.teachDepart.id：Feedback 直接挂 teachDepart
    intParam("textEvaluation.clazz.teachDepart.id") foreach { departId =>
      query.where("textEvaluation.teachDepart.id = :departId", departId)
    }
    // 旧模型 textEvaluation.clazz.* 在 Feedback 上演化为扁平字段
    get("textEvaluation.clazz.crn").filter(org.beangle.commons.lang.Strings.isNotBlank) foreach { crn =>
      query.where("textEvaluation.crn = :crn", crn)
    }
    get("textEvaluation.clazz.course.code").filter(org.beangle.commons.lang.Strings.isNotBlank) foreach { code =>
      query.where("textEvaluation.course.code = :courseCode", code)
    }
    get("textEvaluation.clazz.course.name").filter(org.beangle.commons.lang.Strings.isNotBlank) foreach { name =>
      query.where("textEvaluation.course.name like :courseName", "%" + name + "%")
    }
    get("textEvaluation.teacher.staff.code").filter(org.beangle.commons.lang.Strings.isNotBlank) foreach { code =>
      query.where("textEvaluation.teacher.staff.code = :staffCode", code)
    }
    get("textEvaluation.teacher.name").filter(org.beangle.commons.lang.Strings.isNotBlank) foreach { name =>
      query.where("textEvaluation.teacher.name like :teacherName", "%" + name + "%")
    }
    // 旧参数 textEvaluation.audited：Feedback 无 audited 属性，过滤随模型演进移除（populateConditions 会安全跳过）
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("textEvaluation.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { feedback =>
      val attrs = new JsonObject()
      attrs.add("crn", if (null == feedback.crn) "" else feedback.crn)
      attrs.add("courseCode", if (null == feedback.course) "" else feedback.course.code)
      attrs.add("courseName", if (null == feedback.course) "" else feedback.course.name)
      attrs.add("teacherName", if (null == feedback.teacher) "" else feedback.teacher.name)
      attrs.add("contents", if (null == feedback.contents) "" else feedback.contents)
      attrs.add("audited", "")
      rowResource(feedback.id, "feedbacks", attrs)
    }
    listJson(rows, datas)
  }

  /** 查询下拉项（开课院系）。 */
  @response
  @mapping(value = "options", methods = "get")
  def optionsData(): Json = {
    val rs = new JsonObject()
    val data = new JsonObject()
    val departments = entityDao.search(
      OqlBuilder.from(classOf[Department], "depart").where("depart.teaching = :teaching", true)
        .orderBy("depart.name"))
    data.add("departments", departments.map { d =>
      val o = new JsonObject()
      o.add("id", d.id)
      o.add("name", d.name)
      o
    })
    rs.add("data", data)
    rs
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[Feedback]("id")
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(org.beangle.commons.lang.Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def currentSemesterId: Option[Int] = {
    val query = OqlBuilder.from(classOf[Semester], "semester")
      .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
    entityDao.search(query).headOption.map(_.id)
  }
}
