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
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.Semester
import org.openurp.qos.evaluation.clazz.model.{FinalTeacherScore, QuestionResult}
import org.openurp.qos.evaluation.department.model.{DepartEvaluate, SupervisiorEvaluate}
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 教师总评分数：列表、明细、统计（旧 FinalTeacherScoreAction）。 */
class FinalTeacherScoreWS extends JsonApiWS[FinalTeacherScore] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[FinalTeacherScore], "finalTeacherScore")
    populateConditions(query)
    requiredSemesterId foreach { id =>
      query.where("finalTeacherScore.semester.id = :semesterId", id)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("finalTeacherScore.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { finalScore =>
      val attrs = new JsonObject()
      attrs.add("teacherDepartment",
        if (null == finalScore.teacher || null == finalScore.teacher.department) ""
        else finalScore.teacher.department.name)
      attrs.add("teacherStaffCode",
        if (null == finalScore.teacher || null == finalScore.teacher.staff) "" else finalScore.teacher.staff.code)
      attrs.add("teacherName", if (null == finalScore.teacher) "" else finalScore.teacher.name)
      attrs.add("stdScore", finalScore.stdScore)
      attrs.add("supviScore", finalScore.supviScore)
      attrs.add("departScore", finalScore.departScore)
      attrs.add("score", finalScore.score)
      attrs.add("schoolRank", finalScore.schoolRank)
      attrs.add("departRank", finalScore.departRank)
      val resource = new JsonObject()
      resource.add("id", finalScore.id.toString)
      resource.add("type", "final-teacher-scores")
      resource.add("attributes", attrs)
      resource
    }
    listJsonPaged(rows, datas)
  }

  /** 明细：教师学期问题选项平均分（FinalTeacherScoreInfo.vue）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val finalScore = entityDao.get(classOf[FinalTeacherScore], id)
      if (null != finalScore && null != finalScore.teacher) {
        val query = OqlBuilder.from[Array[Any]](
          s"${classOf[QuestionResult].getName} questionResult, " +
            s"${classOf[org.openurp.qos.evaluation.clazz.model.EvaluateResult].getName} evaluateResult")
        query.select("questionResult.question.contents, questionResult.option.name," +
          " avg(questionResult.score)")
        query.where("questionResult.result.id = evaluateResult.id")
        query.where("evaluateResult.teacher.id = :teacherId", finalScore.teacher.id)
        query.where("evaluateResult.clazz.semester.id = :semesterId", finalScore.semester.id)
        query.groupBy("questionResult.question.contents, questionResult.option.name")
        entityDao.search(query) foreach { a =>
          val row = new JsonObject()
          row.add("questionContent", String.valueOf(a(0)))
          row.add("optionName", if (null == a(1)) "" else String.valueOf(a(1)))
          row.add("averageScore", a(2) match {
            case null => 0d
            case n: Number => n.doubleValue()
            case other => Try(other.toString.toDouble).getOrElse(0d)
          })
          data.add(row)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 统计评教结果（旧 stat()：学生×0.5 + 督导×0.3 + 院系×0.2）。 */
  @response
  @mapping(value = "stat-home", methods = "post")
  def statHome(): JsonObject = {
    val semesterId = intParam("semester.id").orElse(requiredSemesterId)
    if (semesterId.isEmpty) return message("请填写学年学期")
    val sid = semesterId.get
    val semester = entityDao.get(classOf[Semester], sid)

    // 删除历史统计数据
    val removeQuery = OqlBuilder.from(classOf[FinalTeacherScore], "finalScore")
    removeQuery.where("finalScore.semester.id = :semesterId", sid)
    entityDao.remove(entityDao.search(removeQuery))

    val quer = OqlBuilder.from[Array[Any]](
      s"${classOf[QuestionResult].getName} questionR, " +
        s"${classOf[DepartEvaluate].getName} departEvaluate, " +
        s"${classOf[SupervisiorEvaluate].getName} supervisiorEvaluate")
    quer.where("questionR.result.clazz.semester.id = :semesterId", sid)
    quer.where("questionR.result.statType = 1")
    quer.select("questionR.result.teacher.id, supervisiorEvaluate.totalScore," +
      " departEvaluate.totalScore, sum(questionR.score)/count(distinct questionR.result.id)")
    quer.where("questionR.result.clazz.semester.id = departEvaluate.semester.id")
    quer.where("questionR.result.teacher.id = departEvaluate.teacher.id")
    quer.where("questionR.result.clazz.semester.id = supervisiorEvaluate.semester.id")
    quer.where("questionR.result.teacher.id = supervisiorEvaluate.teacher.id")
    quer.groupBy("questionR.result.teacher.id, supervisiorEvaluate.totalScore, departEvaluate.totalScore")
    entityDao.search(quer) foreach { ob =>
      val finalScore = new FinalTeacherScore
      finalScore.teacher = entityDao.get(classOf[Teacher], ob(0).asInstanceOf[Number].longValue())
      finalScore.semester = semester
      val stdAvg = ob(3).toString.toFloat
      finalScore.stdScore = stdAvg * 10
      finalScore.supviScore = ob(1).toString.toFloat
      finalScore.departScore = ob(2).toString.toFloat
      finalScore.score = (stdAvg * 10 * 0.5f + finalScore.supviScore * 0.3f +
        finalScore.departScore * 0.2f).toFloat
      entityDao.saveOrUpdate(finalScore)
    }
    message("统计成功")
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[FinalTeacherScore]("id")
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def requiredSemesterId: Option[Int] = {
    intParam("semester.id").orElse {
      val query = OqlBuilder.from(classOf[Semester], "semester")
        .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
      entityDao.search(query).headOption.map(_.id)
    }
  }
}
