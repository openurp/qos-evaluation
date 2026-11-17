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
import org.openurp.edu.clazz.model.CourseTaker
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import scala.util.Try

/** 评教统计结果：列表、详情、课程详细列表（旧 EvaluateResultStatAction + questionnaireStat FTL 语义）。 */
class EvaluateResultStatWS extends JsonApiWS[CourseEvalStat] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "questionnaireStat")
    populateConditions(query)
    // 视图传 questionnaireStat.clazz.crn / questionnaireStat.clazz.course.name，模型字段为 crn/course
    get("questionnaireStat.clazz.crn").filter(Strings.isNotBlank) foreach { crn =>
      query.where("questionnaireStat.crn = :crn", crn)
    }
    get("questionnaireStat.clazz.course.name").filter(Strings.isNotBlank) foreach { courseName =>
      query.where("questionnaireStat.course.name = :courseName", courseName)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("questionnaireStat.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { stat => rowResource(stat, rowAttrs(stat)) }
    listJson(rows, datas)
  }

  /** 单条统计详情（EvaluateResultStatInfo.vue 复用列表列）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[CourseEvalStat], id)
      if (null != stat) {
        data.add(rowResource(stat, rowAttrs(stat)))
      }
    }
    rs.add("data", data)
    rs
  }

  /** 课程详细列表：data[0] 概要，其后为问题明细分（EvaluateResultStatDetailEvaluateResult.vue）。 */
  @response
  @mapping(value = "detail-evaluate-result", methods = "get")
  def detailEvaluateResult(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[CourseEvalStat], id)
      if (null != stat) {
        val detail = new JsonObject()
        detail.add("id", stat.id.toString)
        detail.add("type", "course-eval-stats")
        detail.add("seqNo", stat.crn.getOrElse(""))
        detail.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
        detail.add("titleName",
          if (null == stat.teacher || stat.teacher.title.isEmpty) "" else stat.teacher.title.get.name)
        detail.add("departName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
        detail.add("disPlayAvgScore", stat.score)
        detail.add("release", enrolledCount(stat))
        detail.add("allTickets", stat.tickets)
        detail.add("validTickets", stat.tickets)
        data.add(detail)

        val options = stat.questionStats.flatMap(_.optionStats.map(_.option)).distinct
          .sortBy(o => -o.proportion)
        stat.questionStats foreach { questionStat =>
          if (null == questionStat.question || !questionStat.question.addition) {
            val row = new JsonObject()
            row.add("id", questionStat.id.toString)
            row.add("type", "course-question-stats")
            row.add("contents", if (null == questionStat.question) "" else questionStat.question.contents)
            val letters = Array("optionA", "optionB", "optionC", "optionD", "optionE")
            letters.zipWithIndex foreach { case (key, idx) =>
              val amount = options.lift(idx) flatMap { o =>
                questionStat.optionStats.find(_.option.id == o.id).map(_.amount)
              }
              row.add(key, amount.getOrElse(""))
            }
            row.add("average", questionStat.score)
            // 当前模型无 stddev 字段，按历史缺失渲染为空
            row.add("stddev", "")
            data.add(row)
          }
        }
      }
    }
    rs.add("data", data)
    rs
  }

  private def rowAttrs(stat: CourseEvalStat): JsonObject = {
    val attrs = new JsonObject()
    attrs.add("semesterName", if (null == stat.semester) "" else stat.semester.name)
    attrs.add("clazzCrn", stat.crn.getOrElse(""))
    attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
    attrs.add("teacherStaffCode", if (null == stat.teacher || null == stat.teacher.staff) "" else stat.teacher.staff.code)
    attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
    attrs.add("departName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
    // 当前模型无问卷维度，问卷名称列按历史缺失渲染为空
    attrs.add("questionnaireName", "")
    attrs.add("validTickets", stat.tickets)
    attrs.add("release", enrolledCount(stat))
    attrs.add("totalScore", stat.score)
    attrs.add("addScore",
      stat.questionStats.filter(qs => null != qs.question && qs.question.addition).map(_.score).sum)
    attrs
  }

  /** 选课人数：按学期+课程序号+课程回查教学任务选课数（旧 release 字段的等价计算）。 */
  private def enrolledCount(stat: CourseEvalStat): Long = {
    if (stat.crn.isEmpty || null == stat.semester || null == stat.course) return 0L
    try {
      val query = OqlBuilder.from[Long](classOf[CourseTaker].getName, "ct")
      query.select("count(*)")
      query.where("ct.clazz.crn = :crn", stat.crn.get)
      query.where("ct.clazz.semester.id = :semesterId", stat.semester.id)
      query.where("ct.clazz.course.id = :courseId", stat.course.id)
      entityDao.search(query).headOption.getOrElse(0L)
    } catch {
      case _: Exception => 0L
    }
  }

  private def rowResource(stat: CourseEvalStat, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", stat.id.toString)
    resource.add("type", "course-eval-stats")
    resource.add("attributes", attrs)
    resource
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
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
