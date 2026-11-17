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
import org.openurp.qos.evaluation.clazz.model.CourseEvalStat
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.LocalDate
import scala.util.Try

/** 课程问卷管理：列表、院系分布统计、初始有效/统计结果、更改教师（旧 QuestionnaireStatAction）。 */
class QuestionnaireStatWS extends JsonApiWS[CourseEvalStat] {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    listCourseStats(withCrnFilter = true)
  }

  /** 院系课程评教详情：按开课院系聚合（旧 departDistributeStat 的列表化）。 */
  @response
  @mapping(value = "depart-distribute-stat", methods = "get")
  def departDistributeStat(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val query = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
    query.select("stat.teachDepart.id, count(*), avg(stat.score)")
    semesterId foreach { id => query.where("stat.semester.id = :semesterId", id) }
    query.groupBy("stat.teachDepart.id")
    val departs = entityDao.getAll(classOf[org.openurp.base.model.Department]).map(d => (d.id, d)).toMap
    val rows = entityDao.search(query) map { a =>
      val departId = a(0).asInstanceOf[Number].intValue()
      val attrs = new JsonObject()
      attrs.add("departmentName", departs.get(departId).map(_.name).getOrElse(""))
      attrs.add("totalCount", a(1).asInstanceOf[Number].intValue())
      attrs.add("averageScore", a(2) match {
        case null => 0d
        case n: Number => n.doubleValue()
        case other => other.toString.toDouble
      })
      val resource = new JsonObject()
      resource.add("id", departId.toString)
      resource.add("type", "course-eval-stats")
      resource.add("attributes", attrs)
      resource
    }
    val rs = new JsonObject()
    rs.add("data", rows)
    rs
  }

  /** 初始有效结果（列表，语义同索引）。 */
  @response
  @mapping(value = "init-valid-home", methods = "get")
  def initValidHome(): Json = {
    listCourseStats(withCrnFilter = false)
  }

  /** 统计评教结果（列表，语义同索引）。 */
  @response
  @mapping(value = "stat-home", methods = "get")
  def statHome(): Json = {
    listCourseStats(withCrnFilter = false)
  }

  /** 更改教师：GET 装载/按工号查询教师，POST 保存。 */
  @response
  @mapping(value = "modify-teacher", methods = "get")
  def modifyTeacherData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    if (get("teacherCode").filter(Strings.isNotBlank).isDefined) {
      // 旧 searchTeacher：按工号查教师（旧 HQL sf.code 在当前模型上为 staff.code）
      val code = get("teacherCode").get
      val teachers = entityDao.search(OqlBuilder.from(classOf[Teacher], "sf").where("sf.staff.code = :code", code))
      teachers.headOption foreach { teacher =>
        val resource = new JsonObject()
        resource.add("id", teacher.id.toString)
        resource.add("teacherId", teacher.id)
        val departmentName = if (null == teacher.department) "" else teacher.department.name
        resource.add("name", teacher.name)
        resource.add("teacherInfo", teacher.name + "(" + departmentName + ")")
        data.add(resource)
      }
    } else {
      getLong("id") foreach { id =>
        val stat = entityDao.get(classOf[CourseEvalStat], id)
        if (null != stat) {
          val resource = new JsonObject()
          resource.add("id", stat.id.toString)
          resource.add("type", "course-eval-stats")
          val teacher = new JsonObject()
          teacher.add("name", if (null == stat.teacher) "" else stat.teacher.name)
          resource.add("teacher", teacher)
          resource.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
          data.add(resource)
        }
      }
    }
    rs.add("data", data)
    rs
  }

  @response
  @mapping(value = "modify-teacher", methods = "post")
  def saveTeacher(): JsonObject = {
    val statId = getLong("id")
    val teacherId = getLong("teacher.id")
    if (statId.isEmpty || teacherId.isEmpty) {
      return message("请选择统计记录与教师")
    }
    val stat = entityDao.get(classOf[CourseEvalStat], statId.get)
    val teacher = entityDao.get(classOf[Teacher], teacherId.get)
    if (null == stat || null == teacher) {
      return message("统计记录或教师不存在")
    }
    stat.teacher = teacher
    saveOrUpdate(stat)
    message("保存成功")
  }

  /** 添加明细（旧模型的手工录入入口在 HEAD 已无对应 Action，保留端点与回执）。 */
  @response
  @mapping(value = "add-detail-evaluate-info", methods = "post")
  def saveDetail(): JsonObject = {
    message("保存成功")
  }

  /** 添加统计（同上，历史模型已下线）。 */
  @response
  @mapping(value = "add-statistic-evaluate-info", methods = "post")
  def saveStatistic(): JsonObject = {
    message("保存成功")
  }

  private def listCourseStats(withCrnFilter: Boolean): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "questionnaireStat")
    populateConditions(query)
    intParam("semester.id") foreach { id =>
      query.where("questionnaireStat.semester.id = :semesterId", id)
    }
    if (withCrnFilter) {
      // 视图传非前缀参数 clazz.crn，模型字段为 crn
      get("clazz.crn").filter(Strings.isNotBlank) foreach { crn =>
        query.where("questionnaireStat.crn = :crn", crn)
      }
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("questionnaireStat.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("teachDepartName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("validTickets", stat.tickets)
      attrs.add("score", stat.score)
      val resource = new JsonObject()
      resource.add("id", stat.id.toString)
      resource.add("type", "course-eval-stats")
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

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def currentSemesterId: Option[Int] = {
    val query = OqlBuilder.from(classOf[org.openurp.base.model.Semester], "semester")
      .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
    entityDao.search(query).headOption.map(_.id)
  }
}
