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
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.Department
import org.openurp.code.edu.model.CourseType
import org.openurp.edu.clazz.model.Clazz
import org.openurp.qos.evaluation.base.model.Questionnaire
import org.openurp.qos.evaluation.clazz.model.QuestionnaireClazz
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

/** 问卷-教学班：课程问卷列表、缺失问卷教学任务列表、单条绑定。 */
class QuestionnaireClazzWS extends JsonApiWS[QuestionnaireClazz] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[QuestionnaireClazz], "questionnaireClazz")
    populateConditions(query)
    query.where("questionnaireClazz.clazz.project = :project", getProject)
    getInt("semester.id") foreach { semesterId =>
      query.where("questionnaireClazz.clazz.semester.id = :semesterId", semesterId)
    }
    val teacherName = get("teacher").orNull
    if (Strings.isNotBlank(teacherName)) {
      query.join("questionnaireClazz.clazz.teachers", "teacher")
      query.where("teacher.name like :teacherName", "%" + teacherName + "%")
    }
    val questionnaireId = getLong("questionnaire.id").getOrElse(-1L)
    if (questionnaireId == 0L) {
      query.where("questionnaireClazz.questionnaire is null")
    } else if (questionnaireId != -1L) {
      query.where("questionnaireClazz.questionnaire.id = :questionnaireId", questionnaireId)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("questionnaireClazz.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { qc =>
      val attrs = new JsonObject()
      attrs.add("crn", qc.clazz.crn)
      attrs.add("courseCode", qc.clazz.course.code)
      attrs.add("courseName", qc.clazz.course.name)
      attrs.add("courseTypeName", qc.clazz.courseType.name)
      attrs.add("questionnaireDescription", if (null == qc.questionnaire) "" else qc.questionnaire.description)
      attrs.add("evaluateByTeacher", if (qc.evaluateByTeacher) "教师评教" else "课程评教")
      attrs.add("teachDepartName", qc.clazz.teachDepart.name)
      attrs.add("teachers", qc.clazz.teachers.map(_.name).mkString(","))
      rowResource(qc.id, "questionnaire-clazzes", attrs)
    }
    listJson(rows, datas)
  }

  /** 查询下拉项（使用问卷/课程类别/开课院系）。 */
  @response
  @mapping(value = "options", methods = "get")
  def optionsData(): Json = {
    val rs = new JsonObject()
    val data = new JsonObject()
    val questionnaires = entityDao.getAll(classOf[Questionnaire]).sortBy(_.description)
    data.add("questionnaires", questionnaires.map(q => option(q.id, q.description)))
    val courseTypes = entityDao.getAll(classOf[CourseType]).sortBy(_.name)
    data.add("courseTypes", courseTypes.map(c => option(c.id, c.name)))
    val departments = entityDao.search(
      OqlBuilder.from(classOf[Department], "depart").where("depart.teaching = :teaching", true)
        .orderBy("depart.name"))
    data.add("departments", departments.map(d => option(d.id, d.name)))
    rs.add("data", data)
    rs
  }

  /** 缺失问卷的教学任务列表（旧 clazzList.ftl）。 */
  @response
  @mapping(value = "clazz-list", methods = "get")
  def clazzList(): Json = {
    val query = OqlBuilder.from(classOf[Clazz], "clazz")
    populateConditions(query)
    query.where("clazz.project = :project", getProject)
    getInt("semester.id") foreach { semesterId =>
      query.where("clazz.semester.id = :semesterId", semesterId)
    }
    val teacherName = get("teacher").orNull
    if (Strings.isNotBlank(teacherName)) {
      query.join("clazz.teachers", "teacher")
      query.where("teacher.name like :teacherName", "%" + teacherName + "%")
    }
    query.where(
      "not exists(from " + classOf[QuestionnaireClazz].getName + " questionnaireClazz" +
        " where questionnaireClazz.clazz = clazz)")
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("clazz.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { clazz =>
      val attrs = new JsonObject()
      attrs.add("crn", clazz.crn)
      attrs.add("courseName", clazz.course.name)
      attrs.add("courseTypeName", clazz.courseType.name)
      attrs.add("teachDepartName", clazz.teachDepart.name)
      attrs.add("teachers", clazz.teachers.map(_.name).mkString(","))
      rowResource(clazz.id, "clazzes", attrs)
    }
    listJson(rows, datas)
  }

  /** 绑定问卷与教学任务（旧 saveQuestionnaireClazz 单条形态）。 */
  @response
  @mapping(methods = "post")
  override def save(): JsonObject = {
    val questionnaireId = getLong("questionnaire.id").getOrElse(0L)
    val clazzId = getLong("clazz.id").getOrElse(0L)
    if (questionnaireId == 0L || clazzId == 0L) {
      return message("请选择问卷和教学任务")
    }
    val questionnaire = entityDao.get(classOf[Questionnaire], questionnaireId)
    val clazz = entityDao.get(classOf[Clazz], clazzId)
    val evaluateByTeacher = get("evaluateByTeacher").exists(v => "1".equals(v) || "true".equalsIgnoreCase(v))
    if (null == questionnaire || null == clazz) {
      return message("问卷或教学任务不存在")
    }
    val query = OqlBuilder.from(classOf[QuestionnaireClazz], "questionnaireClazz")
    query.where("questionnaireClazz.clazz = :clazz", clazz)
    val exists = entityDao.search(query)
    if (exists.isEmpty) {
      val questionnaireClazz = new QuestionnaireClazz()
      questionnaireClazz.questionnaire = questionnaire
      questionnaireClazz.clazz = clazz
      questionnaireClazz.evaluateByTeacher = evaluateByTeacher
      entityDao.saveOrUpdate(questionnaireClazz)
    } else {
      exists foreach { questionnaireClazz =>
        questionnaireClazz.questionnaire = questionnaire
        questionnaireClazz.evaluateByTeacher = evaluateByTeacher
      }
      entityDao.saveOrUpdate(exists)
    }
    message("绑定成功")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[QuestionnaireClazz]("id")
  }

  private def option(id: Number, name: String): JsonObject = {
    val o = new JsonObject()
    o.add("id", id)
    o.add("name", name)
    o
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
