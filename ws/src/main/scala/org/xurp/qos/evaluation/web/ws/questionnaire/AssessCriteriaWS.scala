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
import org.openurp.qos.evaluation.base.model.{AssessCriteria, AssessGrade}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate

/** 评价标准（旧 AssessCriteriaAction）。 */
class AssessCriteriaWS extends JsonApiWS[AssessCriteria] with ProjectSupport {

  @response
  @mapping(value = "list", methods = "get")
  def list(): Json = {
    val query = OqlBuilder.from(classOf[AssessCriteria], "assessCriteria")
    populateConditions(query)
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    if (get(Order.OrderStr).isEmpty && get("sort").isEmpty) query.orderBy("assessCriteria.name")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { criteria =>
      val attrs = new JsonObject()
      attrs.add("name", Option(criteria.name).getOrElse(""))
      attrs.add("beginOn", if (null == criteria.beginOn) "" else criteria.beginOn.toString)
      attrs.add("endOn", criteria.endOn.map(_.toString).getOrElse(""))
      attrs.add("grades", gradesJson(criteria))
      rowResource(criteria.id, "assess-criteria", attrs)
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
        val criteria = entityDao.get(classOf[AssessCriteria], id)
        if (null != criteria) {
          o.add("id", criteria.id.toString)
          o.add("name", Option(criteria.name).getOrElse(""))
          o.add("beginOn", if (null == criteria.beginOn) "" else criteria.beginOn.toString)
          o.add("endOn", criteria.endOn.map(_.toString).getOrElse(""))
          o.add("grades", gradesJson(criteria))
        }
      case None =>
        o.add("id", "")
        o.add("name", "")
        o.add("beginOn", "")
        o.add("endOn", "")
        o.add("grades", new JsonArray())
    }
    data.add(o)
    val rs = new JsonObject()
    rs.add("data", data)
    rs
  }

  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    val criteria = getLong("id") match {
      case Some(id) => entityDao.get(classOf[AssessCriteria], id)
      case None => new AssessCriteria
    }
    if (null == criteria) return message("未找到评价标准")
    criteria.name = escape(get("assessCriteria.name").orNull)
    get("assessCriteria.beginOn").filter(Strings.isNotBlank) foreach { v => criteria.beginOn = LocalDate.parse(v) }
    criteria.endOn = get("assessCriteria.endOn").filter(Strings.isNotBlank).map(LocalDate.parse)
    criteria.grades.clear()
    val count = getInt("criteriaItemCount", 0)
    (0 until count) foreach { i =>
      get(s"criteriaItem$i.name").filter(Strings.isNotBlank).foreach { name =>
        val item = get(s"criteriaItem$i.id").filter(Strings.isNotBlank) match {
          case Some(id) => entityDao.get(classOf[AssessGrade], id.toInt)
          case None => new AssessGrade
        }
        if (null != item) {
          item.name = escape(name)
          item.grade = get(s"criteriaItem$i.grade").filter(Strings.isNotBlank).map(_.toInt).getOrElse(0)
          item.description = get(s"criteriaItem$i.description").filter(Strings.isNotBlank).map(escape).getOrElse(item.name)
          item.minScore = get(s"criteriaItem$i.minScore").filter(Strings.isNotBlank).map(_.toFloat).getOrElse(0f)
          item.maxScore = get(s"criteriaItem$i.maxScore").filter(Strings.isNotBlank).map(_.toFloat).getOrElse(0f)
          item.criteria = criteria
          criteria.grades += item
        }
      }
    }
    if (null == criteria.project) criteria.project = getProject
    entityDao.saveOrUpdate(criteria)
    message("保存成功")
  }

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) return message("请选择一条记录")
    if (ids.contains(1L)) return message("删除失败")
    val query = OqlBuilder.from(classOf[AssessCriteria], "assessCriteria")
    query.where("assessCriteria.id in (:ids)", ids)
    entityDao.remove(entityDao.search(query))
    message("删除成功")
  }

  private def gradesJson(criteria: AssessCriteria): JsonArray = {
    val arr = new JsonArray()
    criteria.grades.toSeq.sortBy(_.minScore).foreach { grade =>
      val o = new JsonObject()
      o.add("id", grade.id.toString)
      o.add("name", Option(grade.name).getOrElse(""))
      o.add("grade", grade.grade)
      o.add("description", Option(grade.description).getOrElse(""))
      o.add("minScore", grade.minScore)
      o.add("maxScore", grade.maxScore)
      arr.add(o)
    }
    arr
  }

  private def escape(value: String): String = {
    if (null == value) value else value.replaceAll("<", "&#60;").replaceAll(">", "&#62;")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[AssessCriteria]("id")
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
