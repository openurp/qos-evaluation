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

import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.{Project, Semester}
import org.openurp.qos.evaluation.clazz.config.FeedbackSwitch
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.format.DateTimeFormatter
import java.time.{Instant, LocalDateTime, ZoneId}
import scala.util.Try

/** 文字评教开关：列表、表单、保存（旧 FeedbackSwitchAction）。 */
class FeedbackSwitchWS extends JsonApiWS[FeedbackSwitch] with ProjectSupport {

  private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val now = Instant.now
    val query = OqlBuilder.from(classOf[FeedbackSwitch], "feedbackSwitch")
    populateConditions(query)
    query.where("feedbackSwitch.project = :project", getProject)
    intParam("semester.id") foreach { semesterId =>
      query.where("feedbackSwitch.semester.id = :semesterId", semesterId)
    }
    // 旧 search 取出 opened 过滤参数但从未用于查询（历史 quirk，保持不生效）
    query.tailOrder("feedbackSwitch.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { feedbackSwitch =>
      val attrs = new JsonObject()
      attrs.add("semesterCode", feedbackSwitch.semester.code)
      attrs.add("opened", isOpened(feedbackSwitch, now))
      attrs.add("beginAt", formatInstant(feedbackSwitch.beginAt))
      attrs.add("endAt", formatInstant(feedbackSwitch.endAt))
      // 旧模型与当前模型均无 openedTeacher/textEvaluateOpened 属性，列按历史缺失渲染为空
      attrs.add("openedTeacher", "")
      attrs.add("textEvaluateOpened", "")
      rowResource(feedbackSwitch.id, "feedback-switches", attrs)
    }
    listJson(rows, datas)
  }

  /** 表单装载（FeedbackSwitchForm.vue 直接读 data[0] 扁平字段）。 */
  @response
  @mapping(value = "form", methods = "get")
  def formData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    intParam("id") foreach { id =>
      val feedbackSwitch = entityDao.get(classOf[FeedbackSwitch], id)
      if (null != feedbackSwitch) {
        val resource = new JsonObject()
        resource.add("id", feedbackSwitch.id.toString)
        resource.add("type", "feedback-switches")
        val semester = new JsonObject()
        semester.add("id", feedbackSwitch.semester.id)
        semester.add("code", feedbackSwitch.semester.code)
        resource.add("semester", semester)
        val project = new JsonObject()
        project.add("id", feedbackSwitch.project.id)
        resource.add("project", project)
        resource.add("opened", isOpened(feedbackSwitch, Instant.now))
        resource.add("beginAt", formatInstant(feedbackSwitch.beginAt))
        resource.add("endAt", formatInstant(feedbackSwitch.endAt))
        data.add(resource)
      }
    }
    rs.add("data", data)
    rs
  }

  /** 表单提交（FeedbackSwitchForm.vue postForm 到 form.jsonapi）。 */
  @response
  @mapping(value = "form", methods = "post")
  def saveForm(): JsonObject = {
    persistSwitch()
  }

  /** 根路径提交（action-map：POST /admin/feedback-switch.jsonapi）。 */
  @response
  @mapping(methods = "post")
  override def save(): JsonObject = {
    persistSwitch()
  }

  private def persistSwitch(): JsonObject = {
    val semesterId = intParam("feedbackSwitch.semester.id").orElse(intParam("semester.id"))
    val beginAt = parseInstant("feedbackSwitch.beginAt")
    val endAt = parseInstant("feedbackSwitch.endAt")
    if (semesterId.isEmpty || beginAt.isEmpty || endAt.isEmpty) {
      return message("请填写学年学期与开始结束时间")
    }
    val semester = entityDao.get(classOf[Semester], semesterId.get)
    if (null == semester) {
      return message("学年学期不存在")
    }
    val project = intParam("feedbackSwitch.project.id") match {
      case Some(projectId) => entityDao.get(classOf[Project], projectId)
      case None => getProject
    }
    val feedbackSwitch = intParam("feedbackSwitch.id") match {
      case Some(switchId) => entityDao.get(classOf[FeedbackSwitch], switchId)
      case None => new FeedbackSwitch()
    }
    if (null == feedbackSwitch) {
      return message("评教开关不存在")
    }
    if (!feedbackSwitch.persisted) {
      // 旧 saveAndRedirect 的同学期重复检查
      val query = OqlBuilder.from(classOf[FeedbackSwitch], "feedbackSwitch")
      query.where("feedbackSwitch.semester.id = :semesterId", semester.id)
      if (entityDao.search(query).nonEmpty) {
        return message("该学期评教开关已存在,请删除后再新增!")
      }
    }
    feedbackSwitch.semester = semester
    feedbackSwitch.project = project
    feedbackSwitch.beginAt = beginAt.get
    feedbackSwitch.endAt = endAt.get
    // openedTeacher/textEvaluateOpened 无模型属性，参数按历史行为忽略
    try {
      saveOrUpdate(feedbackSwitch)
      message("保存成功")
    } catch {
      case _: Exception => message("保存失败")
    }
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[FeedbackSwitch]("id", "semester", "project", "beginAt", "endAt")
  }

  private def isOpened(feedbackSwitch: FeedbackSwitch, now: Instant): Boolean = {
    null != feedbackSwitch.beginAt && null != feedbackSwitch.endAt &&
      !feedbackSwitch.beginAt.isAfter(now) && !feedbackSwitch.endAt.isBefore(now)
  }

  private def formatInstant(instant: Instant): String = {
    if (null == instant) "" else LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(dateTimeFormatter)
  }

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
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
