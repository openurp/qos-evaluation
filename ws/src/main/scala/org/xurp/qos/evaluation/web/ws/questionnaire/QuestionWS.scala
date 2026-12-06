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
import org.openurp.qos.evaluation.base.model.{Indicator, OptionGroup, Question, Questionnaire}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.{Instant, LocalDate}

/** 评教问题（旧 QuestionAction）。 */
class QuestionWS extends JsonApiWS[Question] with ProjectSupport {

  @response
  @mapping(value = "list", methods = "get")
  def list(): Json = {
    val query = OqlBuilder.from(classOf[Question], "question")
    populateConditions(query)
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    if (get(Order.OrderStr).isEmpty && get("sort").isEmpty) query.orderBy("question.priority")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { question =>
      val attrs = new JsonObject()
      val indicator = new JsonObject()
      indicator.add("id", if (null == question.indicator) "" else question.indicator.id.toString)
      indicator.add("name", if (null == question.indicator) "" else Option(question.indicator.name).getOrElse(""))
      attrs.add("indicator", indicator)
      attrs.add("contents", Option(question.contents).getOrElse(""))
      attrs.add("score", question.score)
      attrs.add("priority", question.priority)
      attrs.add("addition", question.addition)
      attrs.add("beginOn", if (null == question.beginOn) "" else question.beginOn.toString)
      attrs.add("endOn", question.endOn.map(_.toString).getOrElse(""))
      rowResource(question.id, "questions", attrs)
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
        val question = entityDao.get(classOf[Question], id)
        if (null != question) {
          o.add("id", question.id.toString)
          o.add("contents", Option(question.contents).getOrElse(""))
          val indicator = new JsonObject()
          indicator.add("id", if (null == question.indicator) "" else question.indicator.id.toString)
          indicator.add("name", if (null == question.indicator) "" else Option(question.indicator.name).getOrElse(""))
          o.add("indicator", indicator)
          o.add("score", question.score)
          o.add("priority", question.priority)
          o.add("addition", question.addition)
          o.add("beginOn", if (null == question.beginOn) "" else question.beginOn.toString)
          o.add("endOn", question.endOn.map(_.toString).getOrElse(""))
          val group = new JsonObject()
          group.add("id", if (null == question.optionGroup) "" else question.optionGroup.id.toString)
          group.add("name", if (null == question.optionGroup) "" else Option(question.optionGroup.name).getOrElse(""))
          o.add("optionGroup", group)
          o.add("remark", "")
        }
      case None =>
        o.add("id", "")
        o.add("contents", "")
        val indicator = new JsonObject()
        indicator.add("id", "")
        indicator.add("name", "")
        o.add("indicator", indicator)
        o.add("score", "")
        o.add("priority", 1)
        o.add("addition", true)
        o.add("beginOn", "")
        o.add("endOn", "")
        val group = new JsonObject()
        group.add("id", "")
        group.add("name", "")
        o.add("optionGroup", group)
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
    val question = getLong("id") match {
      case Some(id) => entityDao.get(classOf[Question], id)
      case None => new Question
    }
    if (null == question) return message("未找到问题")
    question.contents = escape(get("question.contents").orNull)
    getLong("question.indicator.id") foreach { id =>
      question.indicator = entityDao.get(classOf[Indicator], id)
    }
    get("question.score").filter(Strings.isNotBlank) foreach { score => question.score = score.toFloat }
    get("question.priority").filter(Strings.isNotBlank) foreach { priority => question.priority = priority.toInt }
    question.addition = get("question.addition").exists(v => "1" == v || "true".equalsIgnoreCase(v))
    get("question.beginOn").filter(Strings.isNotBlank) foreach { v => question.beginOn = LocalDate.parse(v) }
    question.endOn = get("question.endOn").filter(Strings.isNotBlank).map(LocalDate.parse)
    getLong("question.optionGroup.id") foreach { id =>
      question.optionGroup = entityDao.get(classOf[OptionGroup], id)
    }
    if (null == question.project) question.project = getProject
    question.updatedAt = Instant.now
    entityDao.saveOrUpdate(question)
    message("保存成功")
  }

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) return message("请选择一条记录")
    val query = OqlBuilder.from(classOf[Question], "question")
    query.where("question.id in (:ids)", ids)
    val questions = entityDao.search(query)
    val used = OqlBuilder.from(classOf[Questionnaire], "questionnaire")
    used.join("questionnaire.questions", "question")
    used.where("question in (:questions)", questions)
    if (entityDao.search(used).nonEmpty) return message("删除失败,选择的数据中已有被评教问卷引用")
    entityDao.remove(questions)
    message("删除成功")
  }

  private def escape(value: String): String = {
    if (null == value) value else value.replaceAll("<", "&#60;").replaceAll(">", "&#62;")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[Question]("id")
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
