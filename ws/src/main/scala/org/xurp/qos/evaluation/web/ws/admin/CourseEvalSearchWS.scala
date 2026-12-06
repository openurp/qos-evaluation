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
import org.openurp.base.model.Semester
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 任务-问卷评教结果列表与详情（旧 CourseEvalSearchAction）。 */
class CourseEvalSearchWS extends JsonApiWS[CourseEvalStat] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = getQueryBuilder
    // 视图传 courseEvalStat.clazz.crn，模型字段为 crn（Option[String]），手工翻译条件
    get("courseEvalStat.clazz.crn").filter(Strings.isNotBlank) foreach { crn =>
      query.where("courseEvalStat.crn = :crn", crn)
    }
    // 学年学期：传参则过滤；未传/空串表示查全部。
    // 首次进入的“默认当前学期”由前端显式传入，避免清空后又被后端兜底回当前学期。
    get("semester.id").orElse(get("courseEvalStat.semester.id"))
      .filter(Strings.isNotBlank) foreach { v =>
        Try(v.trim.toInt) foreach { sid =>
          query.where("courseEvalStat.semester.id = :esid", sid)
        }
      }

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("teacherStaffCode", if (null == stat.teacher || null == stat.teacher.staff) "" else stat.teacher.staff.code)
      // 旧模型 avgScore 字段已并入 score（CourseEvalStatAction 写入时即为平均分）
      attrs.add("avgScore", stat.score)
      attrs.add("schoolRank", stat.schoolRank)
      attrs.add("departRank", stat.departRank)
      rowResource(stat.id, "course-eval-stats", attrs)
    }
    listJson(rows, datas)
  }

  /** 统计详情：data[0] 为概要，其后为各问题的选项得分行（CourseEvalSearchInfo.vue）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new org.beangle.commons.json.JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[CourseEvalStat], id)
      if (null != stat) {
        val detail = new JsonObject()
        detail.add("id", stat.id.toString)
        detail.add("type", "course-eval-stats")
        detail.add("crn", stat.crn.getOrElse(""))
        val course = new JsonObject()
        course.add("name", if (null == stat.course) "" else stat.course.name)
        detail.add("course", course)
        val teachDepart = new JsonObject()
        teachDepart.add("name", if (null == stat.teachDepart) "" else stat.teachDepart.name)
        detail.add("teachDepart", teachDepart)
        val teacher = new JsonObject()
        teacher.add("name", if (null == stat.teacher) "" else stat.teacher.name)
        detail.add("teacher", teacher)
        detail.add("tickets", stat.tickets)
        detail.add("score", stat.score)
        data.add(detail)

        // 全量选项按 proportion 降序（旧 FTL options?sort_by("proportion")?reverse），列固定为 optionA..E
        val options = stat.questionStats.flatMap(_.optionStats.map(_.option)).distinct
          .sortBy(o => -o.proportion)
        stat.questionStats foreach { questionStat =>
          val row = new JsonObject()
          row.add("id", questionStat.id.toString)
          row.add("type", "course-question-stats")
          row.add("contents", if (null == questionStat.question) "" else questionStat.question.contents)
          row.add("score", questionStat.score)
          val letters = Array("optionA", "optionB", "optionC", "optionD", "optionE")
          letters.zipWithIndex foreach { case (key, idx) =>
            val option = options.lift(idx)
            val amount = option flatMap { o =>
              questionStat.optionStats.find(_.option.id == o.id).map(_.amount)
            }
            row.add(key, amount.getOrElse(""))
          }
          data.add(row)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 学年学期下拉数据（已开始的学期，倒序）；current 标记当前学期。 */
  @response
  @mapping(value = "semesters", methods = "get")
  def semesters(): Json = {
    val today = LocalDate.now
    val list = entityDao.search(OqlBuilder.from(classOf[Semester], "semester")
      .where("semester.beginOn <= :today", today)
      .orderBy("semester.beginOn desc"))
    val data = new JsonArray()
    list foreach { s =>
      val o = new JsonObject()
      o.add("id", s.id.toString)
      o.add("code", s.code)
      o.add("name", s.name)
      o.add("schoolYear", if (null == s.year) "" else s.year.name)
      o.add("beginOn", s.beginOn.toString)
      o.add("endOn", s.endOn.toString)
      o.add("current", !s.beginOn.isAfter(today) && !s.endOn.isBefore(today))
      data.add(o)
    }
    data
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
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
