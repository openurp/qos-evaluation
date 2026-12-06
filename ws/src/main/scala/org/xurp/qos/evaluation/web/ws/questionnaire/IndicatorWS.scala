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

package org.xurp.qos.evaluation.web.ws.questionnaire

import org.beangle.commons.collection.Order
import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.qos.evaluation.base.model.{Indicator, Question}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.{Instant, LocalDate}

/** 问题类别（旧 IndicatorAction）。 */
class IndicatorWS extends JsonApiWS[Indicator] with ProjectSupport {

  @response
  @mapping(value = "list", methods = "get")
  def list(): Json = {
    val query = OqlBuilder.from(classOf[Indicator], "indicator")
    populateConditions(query)
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    if (get(Order.OrderStr).isEmpty && get("sort").isEmpty) query.orderBy("indicator.code")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { indicator =>
      val attrs = new JsonObject()
      attrs.add("code", Option(indicator.code).getOrElse(""))
      attrs.add("name", Option(indicator.name).getOrElse(""))
      attrs.add("enName", indicator.enName.getOrElse(""))
      attrs.add("beginOn", if (null == indicator.beginOn) "" else indicator.beginOn.toString)
      attrs.add("endOn", indicator.endOn.map(_.toString).getOrElse(""))
      rowResource(indicator.id, "indicators", attrs)
    }
    listJson(rows, datas)
  }

  @response
  @mapping(value = "form", methods = "get")
  def form(): Json = {
    val data = new JsonArray()
    val o = new JsonObject()
    getLong("id") match {
      case Some(id) =>
        val indicator = entityDao.get(classOf[Indicator], id)
        if (null != indicator) {
          o.add("id", indicator.id.toString)
          o.add("code", Option(indicator.code).getOrElse(""))
          o.add("name", Option(indicator.name).getOrElse(""))
          o.add("enName", indicator.enName.getOrElse(""))
          o.add("beginOn", if (null == indicator.beginOn) "" else indicator.beginOn.toString)
          o.add("endOn", indicator.endOn.map(_.toString).getOrElse(""))
          o.add("remark", indicator.remark.getOrElse(""))
        }
      case None =>
        o.add("id", "")
        o.add("code", "")
        o.add("name", "")
        o.add("enName", "")
        o.add("beginOn", "")
        o.add("endOn", "")
        o.add("remark", "")
    }
    data.add(o)
    val rs = new JsonObject()
    rs.add("data", data)
    rs
  }

  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    val indicator = getLong("id") match {
      case Some(id) => entityDao.get(classOf[Indicator], id)
      case None => new Indicator
    }
    if (null == indicator) return message("未找到问题类别")
    indicator.code = get("indicator.code").orNull
    indicator.name = escape(get("indicator.name").orNull)
    indicator.enName = get("indicator.enName").filter(Strings.isNotBlank).map(escape)
    indicator.remark = get("indicator.remark").filter(Strings.isNotBlank).map(escape)
    get("indicator.beginOn").filter(Strings.isNotBlank) foreach { v => indicator.beginOn = LocalDate.parse(v) }
    indicator.endOn = get("indicator.endOn").filter(Strings.isNotBlank).map(LocalDate.parse)
    if (null == indicator.project) indicator.project = getProject
    indicator.updatedAt = Instant.now
    entityDao.saveOrUpdate(indicator)
    message("保存成功")
  }

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) return message("请选择一条记录")
    val query = OqlBuilder.from(classOf[Indicator], "indicator")
    query.where("indicator.id in (:ids)", ids)
    val indicators = entityDao.search(query)
    val used = OqlBuilder.from(classOf[Question], "question")
    used.where("question.indicator in (:indicators)", indicators)
    if (entityDao.search(used).nonEmpty) return message("删除失败,选择的数据中已有被评教问题引用")
    entityDao.remove(indicators)
    message("删除成功")
  }

  private def escape(value: String): String = {
    if (null == value) value else value.replaceAll("<", "&#60;").replaceAll(">", "&#62;")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[Indicator]("id")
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
