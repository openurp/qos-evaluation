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
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.xurp.qos.evaluation.app.department.model.EvaluateSwitch
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.{Instant, LocalDate}
import scala.util.Try

/** 学生评教开关（列表 + form 读写 + 删除）。 */
class EvaluateSwitchWS extends JsonApiWS[EvaluateSwitch] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[EvaluateSwitch], "evaluateSwitch")
    populateConditions(query)
    query.orderBy(get(Order.OrderStr).getOrElse("evaluateSwitch.id"))
    query.limit(QueryHelper.pageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { sw =>
      val attrs = new JsonObject()
      attrs.add("semesterCode", if (sw.semester == null) "" else sw.semester.code)
      attrs.add("questionnaireDesc", if (sw.questionnaire == null) "" else Option(sw.questionnaire.description).getOrElse(""))
      attrs.add("beginOn", if (sw.beginOn != null) sw.beginOn.toString else "")
      attrs.add("endOn", if (sw.endOn != null) sw.endOn.toString else "")
      attrs.add("opened", sw.opened)
      val r = new JsonObject()
      r.add("id", sw.id.toString)
      r.add("type", "evaluate-switches")
      r.add("attributes", attrs)
      r
    }
    listJsonPaged(rows, datas)
  }

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) return message("请选择一条记录")
    val query = OqlBuilder.from(classOf[EvaluateSwitch], "es")
    query.where("es.id in (:ids)", ids)
    entityDao.remove(entityDao.search(query))
    message("删除成功")
  }

  @response
  @mapping(value = "form", methods = "get")
  def form(): JsonObject = {
    val data = getId("id").flatMap(v => Try(v.toLong).toOption)
      .flatMap(id => Option(entityDao.get(classOf[EvaluateSwitch], id))) match {
      case Some(sw) => flatten(sw)
      case None => new JsonObject()
    }
    val rs = new JsonObject()
    val arr = new JsonArray()
    arr.add(data)
    rs.add("data", arr)
    rs
  }

  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    val idOpt = getId("id").flatMap(v => Try(v.toLong).toOption)
    val sw = idOpt match {
      case Some(id) =>
        val existing = entityDao.get(classOf[EvaluateSwitch], id)
        if (existing == null) return message("记录不存在")
        existing
      case None => new EvaluateSwitch
    }
    // 视图统一用 evaluateSwitch.* 前缀（兼容不带前缀）
    val semesterId = get("evaluateSwitch.semester.id").orElse(get("semester.id")).filter(Strings.isNotBlank)
    val questionnaireId = get("evaluateSwitch.questionnaire.id").orElse(get("questionnaire.id")).filter(Strings.isNotBlank)
    semesterId foreach { sid =>
      if (sw.semester == null || sw.semester.id.toString != sid) {
        sw.semester = entityDao.get(classOf[org.openurp.base.model.Semester], sid.toInt)
      }
    }
    questionnaireId foreach { qid =>
      if (sw.questionnaire == null || sw.questionnaire.id.toString != qid) {
        sw.questionnaire = entityDao.get(classOf[org.openurp.qos.evaluation.base.model.Questionnaire], qid.toLong)
      }
    }
    get("evaluateSwitch.opened").orElse(get("opened")) foreach { o => sw.opened = o == "true" || o == "1" }
    get("evaluateSwitch.beginOn").orElse(get("beginOn")).filter(Strings.isNotBlank) foreach { d =>
      sw.beginOn = LocalDate.parse(d)
    }
    get("evaluateSwitch.endOn").orElse(get("endOn")).filter(Strings.isNotBlank) foreach { d =>
      sw.endOn = LocalDate.parse(d)
    }
    if (sw.semester == null || sw.questionnaire == null) {
      return message("请指定学年学期与问卷")
    }
    // 同学期重复开关拦截（与旧 admin StdEvaluateSwitch 语义一致）
    val dup = OqlBuilder.from(classOf[EvaluateSwitch], "es")
    dup.where("es.semester.id = :sid", sw.semester.id)
    dup.where("es.questionnaire.id = :qid", sw.questionnaire.id)
    if (idOpt.isEmpty) {
      dup.where("es.id != :self", sw.id)
      if (entityDao.search(dup).nonEmpty) return message("该学期评教开关已存在,请删除后再新增!")
    }
    entityDao.saveOrUpdate(sw)
    message("保存成功")
  }

  override protected def configJsonApi(ctx: org.beangle.data.json.JsonAPI.Context): Unit = {
    ctx.include[EvaluateSwitch]("id")
  }

  private def flatten(sw: EvaluateSwitch): JsonObject = {
    val o = new JsonObject()
    o.add("id", sw.id.toString)
    o.add("opened", sw.opened)
    o.add("beginOn", if (sw.beginOn != null) sw.beginOn.toString else "")
    o.add("endOn", if (sw.endOn != null) sw.endOn.toString else "")
    if (sw.semester != null) {
      val sem = new JsonObject()
      sem.add("id", sw.semester.id.toString)
      sem.add("code", sw.semester.code)
      o.add("semester", sem)
      o.add("semesterId", sw.semester.id.toString)
    }
    if (sw.questionnaire != null) {
      val q = new JsonObject()
      q.add("id", sw.questionnaire.id.toString)
      q.add("description", Option(sw.questionnaire.description).getOrElse(""))
      o.add("questionnaire", q)
      o.add("questionnaireId", sw.questionnaire.id.toString)
    }
    o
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
