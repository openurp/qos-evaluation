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
import org.openurp.qos.evaluation.base.model.{OptionGroup, Question}
import org.openurp.qos.evaluation.base.model.{Option => QOption}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

/** 选项组（旧 OptionGroupAction）。 */
class OptionGroupWS extends JsonApiWS[OptionGroup] with ProjectSupport {

  @response
  @mapping(value = "list", methods = "get")
  def list(): Json = {
    val query = OqlBuilder.from(classOf[OptionGroup], "optionGroup")
    populateConditions(query)
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    if (get(Order.OrderStr).isEmpty && get("sort").isEmpty) query.orderBy("optionGroup.name")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { group =>
      val attrs = new JsonObject()
      attrs.add("name", Option(group.name).getOrElse(""))
      attrs.add("options", optionsJson(group))
      rowResource(group.id, "option-groups", attrs)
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
        val group = entityDao.get(classOf[OptionGroup], id)
        if (null != group) {
          o.add("id", group.id.toString)
          o.add("name", Option(group.name).getOrElse(""))
          o.add("options", optionsJson(group))
        }
      case None =>
        o.add("id", "")
        o.add("name", "")
        o.add("options", new JsonArray())
    }
    data.add(o)
    val rs = new JsonObject()
    rs.add("data", data)
    rs
  }

  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    val group = getLong("id") match {
      case Some(id) => entityDao.get(classOf[OptionGroup], id)
      case None => new OptionGroup
    }
    if (null == group) return message("未找到选项组")
    group.name = escape(get("optionGroup.name").orNull)
    group.options.clear()
    val count = getInt("optionCount", 0)
    (0 until count) foreach { i =>
      get(s"option$i.name").filter(Strings.isNotBlank).foreach { name =>
        if (name != "--") {
          val option = getLong(s"option$i.id") match {
            case Some(id) => entityDao.get(classOf[QOption], id)
            case None => new QOption
          }
          if (null != option) {
            option.name = escape(name)
            option.proportion = get(s"option$i.proportion").filter(Strings.isNotBlank).map(_.toFloat).getOrElse(0f)
            option.group = group
            group.options += option
          }
        }
      }
    }
    if (null == group.project) group.project = getProject
    entityDao.saveOrUpdate(group)
    message("保存成功")
  }

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) return message("请选择一条记录")
    val query = OqlBuilder.from(classOf[OptionGroup], "optionGroup")
    query.where("optionGroup.id in (:ids)", ids)
    val groups = entityDao.search(query)
    val used = OqlBuilder.from(classOf[Question], "question")
    used.where("question.optionGroup.id in (:ids)", ids)
    if (entityDao.search(used).nonEmpty) return message("删除失败,选择的数据中已有被评教问题引用")
    entityDao.remove(groups)
    message("删除成功")
  }

  private def optionsJson(group: OptionGroup): JsonArray = {
    val arr = new JsonArray()
    group.options.toSeq.sortBy(o => -o.proportion).foreach { option =>
      val o = new JsonObject()
      o.add("id", option.id.toString)
      o.add("name", Option(option.name).getOrElse(""))
      o.add("proportion", option.proportion)
      arr.add(o)
    }
    arr
  }

  private def escape(value: String): String = {
    if (null == value) value else value.replaceAll("<", "&#60;").replaceAll(">", "&#62;")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[OptionGroup]("id")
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
