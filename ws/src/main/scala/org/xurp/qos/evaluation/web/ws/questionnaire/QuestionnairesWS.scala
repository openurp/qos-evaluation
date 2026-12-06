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

import org.beangle.commons.collection.Collections
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.beangle.webmvc.context.ActionContext
import org.openurp.base.model.Project
import org.openurp.qos.evaluation.base.model.{Indicator, OptionGroup, Question, Questionnaire}
import org.openurp.qos.evaluation.base.model.{Option => QOption}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.{Instant, LocalDate}
import scala.collection.mutable
import scala.collection.mutable.ListBuffer

/** 问卷管理 WS：
  * - GET  `` /questionnaires.jsonapi `` 列表（SPEC 六域读）
  * - GET  `` /questionnaires/list|form|info|search-question.jsonapi `` 页面数据
  * - POST `` /questionnaires.jsonapi `` 复合创建（@body JSON，响应带 questionIds/optionIds）
  * - DELETE `` /questionnaires.jsonapi?id= `` 删除
  */
class QuestionnairesWS extends JsonApiWS[Questionnaire] with ProjectSupport {

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[Questionnaire](
      "id", "description", "title", "remark", "beginOn", "endOn", "updatedAt", "questions")
  }

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = search()

  @response
  @mapping(value = "list", methods = "get")
  def list(): Json = search()

  @response
  @mapping(value = "", methods = "delete")
  override def remove(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => scala.util.Try(v.toLong).toOption)
    if (ids.isEmpty) {
      return message("请选择一条记录")
    }
    val query1 = OqlBuilder.from(classOf[Questionnaire], "questionnaire")
    query1.where("questionnaire.id in (:ids)", ids)
    val questionnaires = entityDao.search(query1)
    val qlQuery = OqlBuilder.from(classOf[org.openurp.qos.evaluation.clazz.model.QuestionnaireClazz], "ql")
    qlQuery.where("ql.questionnaire in (:questionnaires)", questionnaires)
    if (entityDao.search(qlQuery).nonEmpty) {
      return message("删除失败,选择的数据中已有被课程问卷引用")
    }
    entityDao.remove(questionnaires)
    message("删除成功")
  }

  /** 复合创建/更新：body 为 QuestionnaireForm 提交的嵌套 JSON。 */
  @response
  @mapping(value = "", methods = "post")
  override def save(): JsonObject = {
    val body = readBody()
    if (Strings.isBlank(body)) {
      return errorJson("请求体为空")
    }
    val root = Json.parseObject(body)
    val questionnaire = new Questionnaire
    questionnaire.project = getProject
    questionnaire.title = root.getString("title")
    questionnaire.description = root.getString("description")
    if (root.contains("remark") && Strings.isNotBlank(root.getString("remark"))) {
      questionnaire.remark = Some(root.getString("remark"))
    }
    questionnaire.beginOn = LocalDate.parse(root.getString("beginOn"))
    if (root.contains("endOn") && Strings.isNotBlank(root.getString("endOn"))) {
      questionnaire.endOn = Some(LocalDate.parse(root.getString("endOn")))
    }
    questionnaire.updatedAt = Instant.now

    val questionIds = ListBuffer[String]()
    val optionIds = ListBuffer[List[String]]()

    val qArr = if (root.contains("questions")) root.getArray("questions") else new JsonArray()
    // 每份问卷复用一个默认题型（indicators 表初始为空，不存在则创建）
    val indicator = ensureIndicator(questionnaire.project)
    var seq = 1
    var i = 0
    while (i < qArr.length) {
      val qo = qArr.get(i).map(_.asInstanceOf[JsonObject]).orNull
      i += 1
      if (qo != null && Strings.isNotBlank(qo.getString("contents"))) {
        val question = new Question
        question.project = questionnaire.project
        question.contents = qo.getString("contents")
        question.score = qo.getInt("score").toFloat
        question.priority = if (qo.contains("priority")) qo.getInt("priority") else seq
        question.indicator = indicator
        question.updatedAt = Instant.now
        question.beginOn = LocalDate.now.minusDays(1)
        seq += 1

        val group = new OptionGroup
        group.project = questionnaire.project
        group.name = if (question.contents.length > 30) question.contents.substring(0, 30) else question.contents
        // 先持久化 group，否则 Option.group 引用未保存实例（TransientPropertyValueException）
        entityDao.saveOrUpdate(group)
        val optArr = if (qo.contains("options")) qo.getArray("options") else new JsonArray()
        val ids = ListBuffer[String]()
        var j = 0
        while (j < optArr.length) {
          val oo = optArr.get(j).map(_.asInstanceOf[JsonObject]).orNull
          j += 1
          if (oo != null && Strings.isNotBlank(oo.getString("name"))) {
            val opt = new QOption
            opt.name = oo.getString("name")
            opt.proportion = if (oo.contains("proportion")) oo.getDouble("proportion").toFloat else 0f
            opt.group = group
            entityDao.saveOrUpdate(opt)
            group.options += opt
            ids += opt.id.toString
          }
        }
        question.optionGroup = group
        entityDao.saveOrUpdate(question)
        questionnaire.questions += question
        questionIds += question.id.toString
        optionIds += ids.toList
      }
    }
    entityDao.saveOrUpdate(questionnaire)

    val data = new JsonObject()
    data.add("id", questionnaire.id.toString)
    data.add("type", "questionnaires")
    val attrs = new JsonObject()
    attrs.add("questionIds", questionIds.toList)
    val optJson = new JsonArray()
    optionIds.foreach { ids =>
      val a = new JsonArray()
      ids.foreach(a.add)
      optJson.add(a)
    }
    attrs.add("optionIds", optJson)
    data.add("attributes", attrs)
    val result = new JsonObject()
    result.add("data", data)
    result
  }

  @response
  @mapping(value = "form", methods = "get")
  def form(): JsonObject = {
    val id = getId("id").getOrElse("")
    val data = if (Strings.isBlank(id)) emptyForm() else detail(id)
    val result = new JsonObject()
    val arr = new JsonArray()
    arr.add(data)
    result.add("data", arr)
    result
  }

  @response
  @mapping(value = "info", methods = "get")
  def infoPage(): JsonObject = {
    val id = getId("id").getOrElse("")
    if (Strings.isBlank(id)) {
      return errorJson("请选择一条记录")
    }
    formDoc(id)
  }

  @response
  @mapping(value = "search-question", methods = "get")
  def searchQuestion(): Json = {
    val builder = OqlBuilder.from(classOf[Question], "question")
    builder.where("question.indicator.beginOn <= :now and (question.indicator.endOn is null or question.indicator.endOn >= :now)",
      LocalDate.now)
    populateConditions(builder)
    builder.orderBy("question.priority")
    builder.limit(QueryHelper.pageLimit)
    val questions = entityDao.search(builder)
    given ctx: Context = buildJsonApiContext()
    val rs = JsonAPI.newJson(questions.map(q => JsonAPI.create(q, "")))
    questions match {
      case p: org.beangle.commons.collection.page.Page[?] =>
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

  // ---------- helpers ----------

  private def readBody(): String = {
    val reader = ActionContext.current.request.getReader
    val sb = new StringBuilder
    var line = reader.readLine()
    while (line != null) {
      sb.append(line)
      line = reader.readLine()
    }
    sb.toString
  }

  private def ensureIndicator(project: Project): Indicator = {
    val query = OqlBuilder.from(classOf[Indicator], "i")
    query.where("i.project = :project", project)
    query.orderBy("i.id")
    val existing = entityDao.search(query)
    if (existing.nonEmpty) {
      existing.head
    } else {
      val indicator = new Indicator
      indicator.project = project
      indicator.code = "DEF"
      indicator.name = "默认题型"
      indicator.beginOn = LocalDate.now.minusDays(1)
      indicator.updatedAt = Instant.now
      entityDao.saveOrUpdate(indicator)
      indicator
    }
  }

  private def emptyForm(): JsonObject = {
    val o = new JsonObject()
    o.add("id", "")
    o.add("title", "")
    o.add("description", "")
    o.add("remark", "")
    o.add("beginOn", "")
    o.add("endOn", "")
    o.add("questions", new JsonArray())
    o
  }

  private def detail(id: String): JsonObject = {
    val questionnaire = entityDao.get(classOf[Questionnaire], id.toLong)
    if (questionnaire == null) emptyForm() else flattenQuestionnaire(questionnaire)
  }

  private def formDoc(id: String): JsonObject = {
    val result = new JsonObject()
    val arr = new JsonArray()
    arr.add(detail(id))
    result.add("data", arr)
    result
  }

  /** 表单/详情视图直接读 data[0] 顶层字段（非 attributes 包裹）。 */
  private def flattenQuestionnaire(q: Questionnaire): JsonObject = {
    val o = new JsonObject()
    o.add("id", q.id.toString)
    o.add("title", Option(q.title).getOrElse(""))
    o.add("description", Option(q.description).getOrElse(""))
    o.add("remark", Option(q.remark).getOrElse(""))
    o.add("beginOn", if (q.beginOn != null) q.beginOn.toString else "")
    o.add("endOn", if (q.endOn != null) q.endOn.toString else "")
    val qs = new JsonArray()
    q.questions.sortBy(_.priority).foreach { question =>
      val qo = new JsonObject()
      qo.add("id", question.id.toString)
      qo.add("contents", question.contents)
      qo.add("score", question.score)
      qo.add("priority", question.priority)
      val ind = new JsonObject()
      ind.add("name", if (question.indicator != null) Option(question.indicator.name).getOrElse("") else "")
      qo.add("indicator", ind)
      val groupJson = new JsonObject()
      val opts = new JsonArray()
      if (question.optionGroup != null) {
        question.optionGroup.options.toSeq.sortBy(_.id).foreach { opt =>
          val oo = new JsonObject()
          oo.add("id", opt.id.toString)
          oo.add("name", Option(opt.name).getOrElse(""))
          oo.add("proportion", opt.proportion)
          opts.add(oo)
        }
      }
      groupJson.add("options", opts)
      qo.add("optionGroup", groupJson)
      qs.add(qo)
    }
    o.add("questions", qs)
    o
  }

  private def errorJson(msg: String): JsonObject = {
    val r = new JsonObject()
    val errors = new JsonArray()
    val e = new JsonObject()
    e.add("detail", msg)
    errors.add(e)
    r.add("errors", errors)
    r
  }
}
