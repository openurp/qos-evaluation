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
import org.beangle.commons.json.{Json, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.Semester
import org.openurp.edu.exam.model.ExamTaker
import org.openurp.qos.evaluation.clazz.model.{EvaluateResult, QuestionResult}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 评教结果管理：列表与问题明细（旧 EvaluateResultAction）。 */
class EvaluateResultWS extends JsonApiWS[EvaluateResult] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val query = getQueryBuilder
    semesterId foreach { id => query.where("evaluateResult.clazz.semester.id = :semesterId", id) }
    // 旧 search 的 statType 为非前缀参数
    intParam("statType") foreach { statType =>
      query.where("evaluateResult.statType = :statType", statType)
    }

    val datas = entityDao.search(query)
    val rows = datas map { result =>
      val attrs = new JsonObject()
      val clazz = result.clazz
      attrs.add("crn", if (null == clazz) "" else clazz.crn)
      attrs.add("courseCode", if (null == clazz || null == clazz.course) "" else clazz.course.code)
      attrs.add("courseName", if (null == clazz || null == clazz.course) "" else clazz.course.name)
      attrs.add("studentCode", if (null == result.student) "" else result.student.code)
      attrs.add("studentName", if (null == result.student) "" else result.student.name)
      attrs.add("teacherName", if (null == result.teacher) "" else result.teacher.name)
      attrs.add("score", result.score)
      attrs.add("evaluateAt", formatInstant(result.updatedAt))
      attrs.add("statType", result.statType)
      val resource = new JsonObject()
      resource.add("id", result.id.toString)
      resource.add("type", "evaluate-results")
      resource.add("attributes", attrs)
      resource
    }
    listJson(rows, datas)
  }

  /** 课程问卷详细结果：按题目优先级排序的问题明细（EvaluateResultInfo.vue）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new org.beangle.commons.json.JsonArray()
    getLong("id") foreach { id =>
      val result = entityDao.get(classOf[EvaluateResult], id)
      if (null != result) {
        val query = OqlBuilder.from(classOf[QuestionResult], "questionResult")
        query.where("questionResult.result = :result", result)
        val questionResults = entityDao.search(query)
        questionResults.sortWith((x, y) => x.question.priority < y.question.priority)
        questionResults foreach { questionResult =>
          val row = new JsonObject()
          row.add("id", questionResult.id.toString)
          row.add("type", "question-results")
          row.add("indicatorName",
            if (null == questionResult.indicator) "" else questionResult.indicator.name)
          row.add("questionContents",
            if (null == questionResult.question) "" else questionResult.question.contents)
          row.add("optionName", if (null == questionResult.option) "" else questionResult.option.name)
          row.add("score", questionResult.score)
          data.add(row)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 批量设置有效/无效（旧 updateState，参数 ids + isEvaluate）。 */
  @response
  @mapping(value = "update-state", methods = "post")
  def updateState(): JsonObject = {
    val ids = getRemoveIds().flatMap(v => Try(v.toLong).toOption)
    val state = intParam("isEvaluate").orElse(intParam("statType"))
    if (ids.isEmpty) return message("请选择一条记录")
    if (state.isEmpty) return message("缺少状态参数")
    val results = entityDao.find(classOf[EvaluateResult], ids)
    results foreach { result => result.statType = state.get }
    entityDao.saveOrUpdate(results)
    message("设置成功")
  }

  /** 将考试违纪学生的评教置为无效（旧 changeToInvalid）。 */
  @response
  @mapping(value = "change-to-invalid", methods = "post")
  def changeToInvalid(): JsonObject = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val query = OqlBuilder.from(classOf[EvaluateResult], "evaluateResult")
    semesterId foreach { id => query.where("evaluateResult.clazz.semester.id = :semesterId", id) }
    try {
      val results = entityDao.search(query)
      var changed = 0
      results foreach { result =>
        if (null != result.clazz && null != result.student) {
          val builder = OqlBuilder.from(classOf[ExamTaker], "examTaker")
          builder.where("examTaker.clazz = :clazz", result.clazz)
          builder.where("examTaker.std = :std", result.student)
          val takes = entityDao.search(builder)
          if (takes.nonEmpty && null != takes.head.examStatus && "违纪".equals(takes.head.examStatus.name)
            && result.statType != 0) {
            result.statType = 0
            changed += 1
          }
        }
      }
      entityDao.saveOrUpdate(results)
      message("已将 " + changed + " 条评教置为无效")
    } catch {
      case _: Exception => message("操作失败")
    }
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[EvaluateResult]("id")
  }

  private def formatInstant(instant: java.time.Instant): String = {
    if (null == instant) ""
    else java.time.LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault())
      .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def currentSemesterId: Option[Int] = {
    val query = OqlBuilder.from(classOf[Semester], "semester")
      .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
    entityDao.search(query).headOption.map(_.id)
  }
}
