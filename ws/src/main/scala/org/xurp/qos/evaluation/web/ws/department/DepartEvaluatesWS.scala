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
import org.beangle.security.Securities
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.qos.evaluation.base.model.Questionnaire
import org.openurp.qos.evaluation.department.model.{DepartEvaluate, DepartQuestion}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.Instant
import scala.util.Try

/** 院系问卷评教（SPEC：GET /department/depart-evaluates.jsonapi + form 读写）。 */
class DepartEvaluatesWS extends JsonApiWS[DepartEvaluate] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[DepartEvaluate], "departEvaluate")
    // 旧逻辑按当前登录教师的院系过滤；管理员等非教师身份放行全量（UAT 六域读用 admin 会话）
    val teacherQuery = OqlBuilder.from(classOf[Teacher], "s")
      .where("s.staff.code = :code", Securities.user)
      .where(":project in elements(s.projects)", getProject)
    entityDao.search(teacherQuery).headOption foreach { t =>
      query.where("departEvaluate.department.id = :deptId", t.department.id)
    }
    getBoolean("passed") match {
      case Some(true) => query.where("departEvaluate.totalScore is not null")
      case Some(false) => query.where("departEvaluate.totalScore is null")
      case None =>
    }
    get("departEvaluate.semester.id").filter(Strings.isNotBlank) foreach { id =>
      query.where("departEvaluate.semester.id = :sid", id.toInt)
    }
    populateConditions(query)
    query.orderBy(get(Order.OrderStr).getOrElse("departEvaluate.teacher.staff.code"))
    query.tailOrder("departEvaluate.id")
    query.limit(QueryHelper.pageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { de =>
      val attrs = new JsonObject()
      val teacher = de.teacher
      attrs.add("staffCode", if (teacher == null || teacher.staff == null) "" else teacher.staff.code)
      attrs.add("teacherName", if (teacher == null) "" else teacher.name)
      attrs.add("genderName", if (teacher == null || teacher.gender == null) "" else teacher.gender.name)
      attrs.add("departmentName", if (de.department == null) "" else de.department.name)
      attrs.add("totalScore", de.totalScore)
      rowResource(de.id, "depart-evaluates", attrs)
    }
    listJsonPaged(rows, datas)
  }

  /** 表单加载：data[0] 顶层扁平字段 + questions 数组（视图 extractQuestions 兼容）。 */
  @response
  @mapping(value = "form", methods = "get")
  def form(): JsonObject = {
    val idOpt = getId("id").flatMap(v => Try(v.toLong).toOption)
    val data = idOpt.flatMap(id => Option(entityDao.get(classOf[DepartEvaluate], id))) match {
      case Some(de) => flatten(de)
      case None => new JsonObject()
    }
    val rs = new JsonObject()
    val arr = new JsonArray()
    arr.add(data)
    rs.add("data", arr)
    rs
  }

  /** 表单提交：`{questionId}_score` 打分（与旧 saveAndRedirect 一致）。 */
  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    val idOpt = getId("id").flatMap(v => Try(v.toLong).toOption)
    val deOpt = idOpt.flatMap(id => Option(entityDao.get(classOf[DepartEvaluate], id)))
    if (deOpt.isEmpty) {
      message("记录不存在")
    } else {
      val de = deOpt.get
        val byId = de.questionResults.map(qr => qr.question.id -> qr).toMap
        de.questionnaire match {
          case null =>
          case questionnaire =>
            questionnaire.questions foreach { question =>
              val scoreOpt = getFloat(s"${question.id}_score")
              scoreOpt foreach { score =>
                byId.get(question.id) match {
                  case Some(qr) => qr.score = score
                  case None =>
                    val qr = new DepartQuestion
                    qr.question = question
                    qr.result = de
                    qr.score = score
                    de.questionResults += qr
                }
              }
            }
        }
        de.calTotalScore()
        de.evaluateAt = Instant.now
        entityDao.saveOrUpdate(de)
        message("提交成功")
    }
  }

  override protected def configJsonApi(ctx: org.beangle.data.json.JsonAPI.Context): Unit = {
    ctx.include[DepartEvaluate]("id")
  }

  private def flatten(de: DepartEvaluate): JsonObject = {
    val o = new JsonObject()
    o.add("id", de.id.toString)
    o.add("totalScore", de.totalScore)
    if (de.semester != null) {
      val sem = new JsonObject()
      sem.add("id", de.semester.id.toString)
      sem.add("code", de.semester.code)
      o.add("semester", sem)
    }
    if (de.teacher != null) {
      val t = new JsonObject()
      t.add("id", de.teacher.id.toString)
      t.add("name", de.teacher.name)
      if (de.teacher.staff != null) {
        val staff = new JsonObject()
        staff.add("code", de.teacher.staff.code)
        t.add("staff", staff)
      }
      if (de.teacher.department != null) {
        val d = new JsonObject()
        d.add("name", de.teacher.department.name)
        t.add("department", d)
      }
      o.add("teacher", t)
    }
    if (de.questionnaire != null) {
      val q = new JsonObject()
      q.add("id", de.questionnaire.id.toString)
      q.add("totalScore", de.questionnaire.totalScore)
      o.add("questionnaire", q)
      val qs = new JsonArray()
      de.questionnaire.questions.sortBy(_.priority).foreach { question =>
        val qo = new JsonObject()
        qo.add("id", question.id.toString)
        qo.add("contents", question.contents)
        qo.add("score", question.score)
        qo.add("priority", question.priority)
        val ind = new JsonObject()
        ind.add("name", if (question.indicator != null) Option(question.indicator.name).getOrElse("") else "")
        qo.add("indicator", ind)
        qs.add(qo)
      }
      o.add("questions", qs)
    }
    o
  }

  private def rowResource(id: Long, typ: String, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id.toString)
    resource.add("type", typ)
    resource.add("attributes", attrs)
    resource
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
