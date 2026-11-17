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
import org.openurp.qos.evaluation.department.model.{SupervisiorEvaluate, SupervisiorQuestion}
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.Instant
import scala.util.Try

/** 督导评教（列表 + form 读写）。 */
class SupervisiorEvaluateWS extends JsonApiWS[SupervisiorEvaluate] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[SupervisiorEvaluate], "supervisiorEvaluate")
    populateConditions(query)
    query.orderBy(get(Order.OrderStr).getOrElse("supervisiorEvaluate.teacher.staff.code"))
    query.tailOrder("supervisiorEvaluate.id")
    query.limit(QueryHelper.pageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { se =>
      val attrs = new JsonObject()
      val teacher = se.teacher
      attrs.add("staffCode", if (teacher == null || teacher.staff == null) "" else teacher.staff.code)
      attrs.add("teacherName", if (teacher == null) "" else teacher.name)
      attrs.add("gender", if (teacher == null || teacher.gender == null) "" else teacher.gender.name)
      attrs.add("department", if (se.department == null) "" else se.department.name)
      attrs.add("teachDepart", if (teacher == null || teacher.department == null) "" else teacher.department.name)
      attrs.add("evaluateState", if (se.totalScore == null) "未评" else "已评")
      attrs.add("totalScore", se.totalScore)
      val r = new JsonObject()
      r.add("id", se.id.toString)
      r.add("type", "supervisior-evaluates")
      r.add("attributes", attrs)
      r
    }
    listJsonPaged(rows, datas)
  }

  @response
  @mapping(value = "form", methods = "get")
  def form(): JsonObject = {
    val data = getId("id").flatMap(v => Try(v.toLong).toOption)
      .flatMap(id => Option(entityDao.get(classOf[SupervisiorEvaluate], id))) match {
      case Some(se) => flatten(se)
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
    val seOpt = idOpt.flatMap(id => Option(entityDao.get(classOf[SupervisiorEvaluate], id)))
    if (seOpt.isEmpty) {
      message("记录不存在")
    } else {
      val se = seOpt.get
      val byId = se.questionResults.map(qr => qr.question.id -> qr).toMap
      if (se.questionnaire != null) {
        se.questionnaire.questions foreach { question =>
          getFloat(s"${question.id}_score") foreach { score =>
            byId.get(question.id) match {
              case Some(qr) => qr.score = score
              case None =>
                val qr = new SupervisiorQuestion
                qr.question = question
                qr.result = se
                qr.score = score
                se.questionResults += qr
            }
          }
        }
      }
      se.calTotalScore()
      se.evaluateAt = Instant.now
      entityDao.saveOrUpdate(se)
      message("提交成功")
    }
  }

  override protected def configJsonApi(ctx: org.beangle.data.json.JsonAPI.Context): Unit = {
    ctx.include[SupervisiorEvaluate]("id")
  }

  private def flatten(se: SupervisiorEvaluate): JsonObject = {
    val o = new JsonObject()
    o.add("id", se.id.toString)
    o.add("totalScore", se.totalScore)
    if (se.semester != null) {
      val sem = new JsonObject()
      sem.add("id", se.semester.id.toString)
      o.add("semester", sem)
    }
    if (se.teacher != null) {
      val t = new JsonObject()
      t.add("id", se.teacher.id.toString)
      t.add("name", se.teacher.name)
      if (se.teacher.staff != null) {
        val staff = new JsonObject()
        staff.add("code", se.teacher.staff.code)
        t.add("staff", staff)
      }
      if (se.teacher.department != null) {
        val d = new JsonObject()
        d.add("name", se.teacher.department.name)
        t.add("department", d)
      }
      o.add("teacher", t)
    }
    if (se.questionnaire != null) {
      val q = new JsonObject()
      q.add("id", se.questionnaire.id.toString)
      q.add("totalScore", se.questionnaire.totalScore)
      o.add("questionnaire", q)
      val qs = new JsonArray()
      se.questionnaire.questions.sortBy(_.priority).foreach { question =>
        val qo = new JsonObject()
        qo.add("id", question.id.toString)
        qo.add("contents", question.contents)
        qo.add("score", question.score)
        val ind = new JsonObject()
        ind.add("name", if (question.indicator != null) Option(question.indicator.name).getOrElse("") else "")
        qo.add("indicator", ind)
        qs.add(qo)
      }
      o.add("questions", qs)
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
