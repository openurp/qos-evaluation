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
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.{Project, Semester}
import org.openurp.edu.clazz.model.Clazz
import org.openurp.qos.evaluation.clazz.config.StdEvaluateSwitch
import org.openurp.qos.evaluation.clazz.model.QuestionnaireClazz
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.format.DateTimeFormatter
import java.time.{Instant, LocalDateTime, ZoneId}

/** 学生问卷评教开关：列表（含已/未设置问卷课程数）、表单、保存。 */
class StdEvaluateSwitchWS extends JsonApiWS[StdEvaluateSwitch] with ProjectSupport {

  private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val now = Instant.now
    val query = OqlBuilder.from(classOf[StdEvaluateSwitch], "stdEvaluateSwitch")
    populateConditions(query)
    query.where("stdEvaluateSwitch.project = :project", getProject)
    getInt("semester.id") foreach { semesterId =>
      query.where("stdEvaluateSwitch.semester.id = :semesterId", semesterId)
    }
    // 旧模型没有 opened 属性，开放状态按 beginAt/endAt 时间窗判定（旧 HQL stdEvaluateSwitch.opened 无法解析）
    get("evaluateSwitch.opened").filter(Strings.isNotBlank) foreach { opened =>
      val window = "stdEvaluateSwitch.beginAt <= :now and stdEvaluateSwitch.endAt >= :now"
      if ("1".equals(opened) || "true".equalsIgnoreCase(opened)) query.where(window, now)
      else query.where("not (" + window + ")", now)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("stdEvaluateSwitch.id")
    query.limit(getPageLimit)

    val setCounts = setClazzCounts
    val unsetCounts = unsetClazzCounts

    val datas = entityDao.search(query)
    val rows = datas map { evaluateSwitch =>
      val attrs = new JsonObject()
      attrs.add("semesterCode", evaluateSwitch.semester.code)
      attrs.add("opened", isOpened(evaluateSwitch, now))
      attrs.add("beginAt", formatInstant(evaluateSwitch.beginAt))
      attrs.add("endAt", formatInstant(evaluateSwitch.endAt))
      attrs.add("setClazzCount", setCounts.getOrElse(evaluateSwitch.semester.id, 0))
      attrs.add("unsetClazzCount", unsetCounts.getOrElse(evaluateSwitch.semester.id, 0))
      val resource = new JsonObject()
      resource.add("id", evaluateSwitch.id.toString)
      resource.add("type", "std-evaluate-switches")
      resource.add("attributes", attrs)
      resource
    }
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

  /** 表单装载（StdEvaluateSwitchForm.vue 直接读 data[0] 扁平字段）。 */
  @response
  @mapping(value = "form", methods = "get")
  def formData(): Json = {
    flatInfo()
  }

  /** 查看（StdEvaluateSwitchInfo.vue 直接读 data[0] 扁平字段）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    flatInfo()
  }

  /** 表单提交（视图 postForm 到 form.jsonapi，参数前缀 stdEvaluateSwitch.*）。 */
  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    persistSwitch()
  }

  /** 根路径提交（SPEC：POST /admin/std-evaluate-switch.jsonapi，参数前缀 evaluateSwitch.*）。 */
  @response
  @mapping(methods = "post")
  override def save(): JsonObject = {
    persistSwitch()
  }

  private def flatInfo(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getInt("id") foreach { id =>
      val evaluateSwitch = entityDao.get(classOf[StdEvaluateSwitch], id)
      if (null != evaluateSwitch) {
        val resource = new JsonObject()
        resource.add("id", evaluateSwitch.id.toString)
        resource.add("type", "std-evaluate-switches")
        val semester = new JsonObject()
        semester.add("id", evaluateSwitch.semester.id)
        semester.add("code", evaluateSwitch.semester.code)
        resource.add("semester", semester)
        val project = new JsonObject()
        project.add("id", evaluateSwitch.project.id)
        resource.add("project", project)
        resource.add("opened", isOpened(evaluateSwitch, Instant.now))
        resource.add("beginAt", formatInstant(evaluateSwitch.beginAt))
        resource.add("endAt", formatInstant(evaluateSwitch.endAt))
        data.add(resource)
      }
    }
    rs.add("data", data)
    rs
  }

  private def persistSwitch(): JsonObject = {
    val semesterId = firstInt("stdEvaluateSwitch.semester.id", "evaluateSwitch.semester.id")
    val beginAt = firstInstant("stdEvaluateSwitch.beginAt", "evaluateSwitch.beginAt")
    val endAt = firstInstant("stdEvaluateSwitch.endAt", "evaluateSwitch.endAt")
    if (semesterId.isEmpty || beginAt.isEmpty || endAt.isEmpty) {
      return message("请填写学年学期与开始结束时间")
    }
    val semester = entityDao.get(classOf[Semester], semesterId.get)
    if (null == semester) {
      return message("学年学期不存在")
    }
    val project = firstInt("stdEvaluateSwitch.project.id", "evaluateSwitch.project.id") match {
      case Some(projectId) => entityDao.get(classOf[Project], projectId)
      case None => getProject
    }
    val evaluateSwitch = firstInt("stdEvaluateSwitch.id", "evaluateSwitch.id") match {
      case Some(switchId) => entityDao.get(classOf[StdEvaluateSwitch], switchId)
      case None => new StdEvaluateSwitch()
    }
    if (null == evaluateSwitch) {
      return message("评教开关不存在")
    }
    if (!evaluateSwitch.persisted) {
      val query = OqlBuilder.from(classOf[StdEvaluateSwitch], "evaluateSwitch")
      query.where("evaluateSwitch.semester.id = :semesterId", semester.id)
      query.where("evaluateSwitch.project.id = :projectId", project.id)
      if (entityDao.search(query).nonEmpty) {
        return message("该学期评教开关已存在,请删除后再新增!")
      }
    }
    evaluateSwitch.semester = semester
    evaluateSwitch.project = project
    evaluateSwitch.beginAt = beginAt.get
    evaluateSwitch.endAt = endAt.get
    try {
      saveOrUpdate(evaluateSwitch)
      message("保存成功")
    } catch {
      case _: Exception => message("保存失败")
    }
  }

  /** 已设置问卷课程数（按学期分组，移植旧 search 的 countMap）。 */
  private def setClazzCounts: Map[Int, Int] = {
    val query = OqlBuilder.from[Array[Any]](classOf[QuestionnaireClazz].getName, "questionnaireClazz")
    query.where("questionnaireClazz.clazz.project = :project", getProject)
    getInt("semester.id") foreach { semesterId =>
      query.where("questionnaireClazz.clazz.semester.id = :semesterId", semesterId)
    }
    query.groupBy("questionnaireClazz.clazz.semester.id")
    query.select("questionnaireClazz.clazz.semester.id, count(*)")
    toCountMap(entityDao.search(query))
  }

  /** 未设置问卷课程数（按学期分组，移植旧 search 的 clazzCountMap）。 */
  private def unsetClazzCounts: Map[Int, Int] = {
    val query = OqlBuilder.from[Array[Any]](classOf[Clazz].getName, "clazz")
    query.where("clazz.project = :project", getProject)
    getInt("semester.id") foreach { semesterId =>
      query.where("clazz.semester.id = :semesterId", semesterId)
    }
    query.where(
      "not exists(from " + classOf[QuestionnaireClazz].getName + " questionnaireClazz" +
        " where questionnaireClazz.clazz = clazz)")
    query.groupBy("clazz.semester.id")
    query.select("clazz.semester.id, count(*)")
    toCountMap(entityDao.search(query))
  }

  private def toCountMap(rows: Seq[Array[Any]]): Map[Int, Int] = {
    rows.map { a =>
      (a(0).asInstanceOf[Number].intValue(), a(1).asInstanceOf[Number].intValue())
    }.toMap
  }

  private def isOpened(evaluateSwitch: StdEvaluateSwitch, now: Instant): Boolean = {
    null != evaluateSwitch.beginAt && null != evaluateSwitch.endAt &&
      !evaluateSwitch.beginAt.isAfter(now) && !evaluateSwitch.endAt.isBefore(now)
  }

  private def formatInstant(instant: Instant): String = {
    if (null == instant) "" else LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(dateTimeFormatter)
  }

  private def firstInt(names: String*): Option[Int] = {
    names.view.flatMap(name => getInt(name)).headOption
  }

  private def firstInstant(names: String*): Option[Instant] = {
    names.view.flatMap(parseInstant).headOption
  }

  private def parseInstant(name: String): Option[Instant] = {
    get(name).filter(Strings.isNotBlank) flatMap { value =>
      val cleaned = value.trim.replace(' ', 'T')
      try {
        Some(LocalDateTime.parse(cleaned).atZone(ZoneId.systemDefault()).toInstant)
      } catch {
        case _: Exception =>
          try {
            Some(Instant.parse(cleaned))
          } catch {
            case _: Exception => None
          }
      }
    }
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[StdEvaluateSwitch]("id", "semester", "project", "beginAt", "endAt")
  }
}
