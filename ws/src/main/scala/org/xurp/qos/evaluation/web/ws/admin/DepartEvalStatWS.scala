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
import org.openurp.base.model.{Department, Semester}
import org.openurp.code.edu.model.EducationLevel
import org.openurp.qos.evaluation.base.model.Questionnaire
import org.openurp.qos.evaluation.clazz.model.{DepartEvalStat, QuestionResult, SchoolEvalStat}
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.time.{Instant, LocalDate}
import scala.util.Try

/** 院系-问卷评教结果统计（恢复旧 DepartEvalStatAction：列表、初始化统计、全校统计）。 */
class DepartEvalStatWS extends JsonApiWS[DepartEvalStat] with ProjectSupport {

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val query = OqlBuilder.from(classOf[DepartEvalStat], "departEvalStat")
    populateConditions(query)
    semesterId foreach { id => query.where("departEvalStat.semester.id = :semesterId", id) }
    // 旧 FTL 以 totalScore 排序，模型已改为 avgScore，排序键做等价替换
    get(Order.OrderStr).orElse(get("sort")).map(_.replace("totalScore", "avgScore")) match {
      case Some(order) => query.orderBy(order)
      case None => query.orderBy("departEvalStat.avgScore desc")
    }
    query.tailOrder("departEvalStat.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("departmentName", if (null == stat.department) "" else stat.department.name)
      attrs.add("totalScore", stat.avgScore)
      attrs.add("avgScore", stat.avgScore)
      attrs.add("courseCount", stat.courseCount)
      rowResource(stat.id, "depart-eval-stats", attrs)
    }
    listJson(rows, datas)
  }

  /** 统计页表单选项（DepartEvalStatStatHome.vue 装载培养层次/院系）。 */
  @response
  @mapping(value = "stat-home", methods = "get")
  def statHome(): Json = {
    val rs = new JsonObject()
    val data = new JsonObject()
    val teachingDeparts = entityDao.search(
      OqlBuilder.from(classOf[Department], "depart").where("depart.teaching = :tea", true))
    data.add("departments", teachingDeparts.map(d => option(d.id, d.name)))
    val educations = entityDao.getAll(classOf[EducationLevel])
    data.add("educations", educations.map(e => option(e.id, e.name)))
    currentSemesterId foreach { id => data.add("currentSemesterId", id) }
    rs.add("data", data)
    rs
  }

  /** 初始化/重新统计（旧 stat()：先清后算，按院系聚合）。 */
  @response
  @mapping(value = "stat-home", methods = "post")
  def stat(): JsonObject = {
    val departParam = get("departIds").filter(Strings.isNotBlank)
    if (departParam.isEmpty) {
      return message("请选择所在院系")
    }
    // 旧逻辑解析 educatIds（历史拼写），但教育层次过滤在查询中被注释，仅校验参数存在
    if (get("educatIds").orElse(get("educationIds")).isEmpty) {
      return message("请选择培养层次")
    }
    val departmentIds = Strings.splitToInt(departParam.get)
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    if (semesterId.isEmpty) {
      return message("当前学期不存在")
    }
    val sid = semesterId.get
    val semester = entityDao.get(classOf[Semester], sid)

    // 删除历史统计数据（旧 remove(educationTypeIds, departmentIds, semesterId) 忽略过滤条件，按学期清空）
    val oldQuery = OqlBuilder.from(classOf[DepartEvalStat], "oldStat")
    oldQuery.where("oldStat.semester.id = :semesterId", sid)
    entityDao.remove(entityDao.search(oldQuery))

    val query = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    query.where("questionR.result.clazz.semester.id = :semesterId", sid)
    query.where("questionR.result.statType = 1")
    query.where("questionR.question.addition = false")
    query.where("questionR.result.department.id in (:depIds)", departmentIds)
    query.select("questionR.result.department.id, sum(questionR.score)/count(distinct questionR.result.id)," +
      " count(distinct questionR.result.clazz.id)")
    query.groupBy("questionR.result.department.id")
    entityDao.search(query) foreach { row =>
      val stat = new DepartEvalStat()
      stat.department = entityDao.get(classOf[Department], row(0).asInstanceOf[Number].intValue())
      stat.semester = semester
      stat.project = getProject
      stat.avgScore = row(1).asInstanceOf[Number].doubleValue() * 10
      stat.courseCount = row(2).asInstanceOf[Number].intValue()
      stat.updatedAt = Instant.now
      entityDao.saveOrUpdate(stat)
    }
    message("统计成功")
  }

  /** 学校问卷评教总分统计：按问卷聚合展示；全校聚合结果落 SchoolEvalStat（模型无问卷维度）。 */
  @response
  @mapping(value = "school-stat")
  def schoolStat(): Json = {
    val semesterId = intParam("semester.id").orElse(currentSemesterId)
    val semester = semesterId.map(entityDao.get(classOf[Semester], _))
    semester foreach { s =>
      val existing = OqlBuilder.from(classOf[SchoolEvalStat], "schoolEvalStat")
      existing.where("schoolEvalStat.semester.id = :semesterId", s.id)
      if (entityDao.search(existing).isEmpty) {
        val overall = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
        overall.where("questionR.result.clazz.semester.id = :semesterId", s.id)
        overall.where("questionR.result.statType = 1")
        overall.where("questionR.question.addition = false")
        overall.select("sum(questionR.score)/count(distinct questionR.result.id)," +
          " count(distinct questionR.result.clazz.id)")
        entityDao.search(overall).headOption foreach { row =>
          // 无评教数据时聚合结果为一行 NULL，不能直接 asInstanceOf[Number]
          if (null != row(0)) {
            val schoolStat = new SchoolEvalStat()
            schoolStat.semester = s
            schoolStat.project = getProject
            schoolStat.avgScore = row(0).asInstanceOf[Number].doubleValue() * 10
            schoolStat.courseCount =
              if (null == row(1)) 0 else row(1).asInstanceOf[Number].intValue()
            schoolStat.updatedAt = Instant.now
            entityDao.saveOrUpdate(schoolStat)
          }
        }
      }
    }

    val query = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    semesterId foreach { id => query.where("questionR.result.clazz.semester.id = :semesterId", id) }
    query.where("questionR.result.statType = 1")
    query.where("questionR.question.addition = false")
    query.select("questionR.result.questionnaire.id, sum(questionR.score)/count(distinct questionR.result.id)," +
      " count(distinct questionR.result.clazz.id)")
    query.groupBy("questionR.result.questionnaire.id")
    val questionnaires = entityDao.getAll(classOf[Questionnaire]).map(q => (q.id, q)).toMap
    val semesterLabel = semester map { s =>
      val schoolYear = if (null == s.year) s.code else s.year.name
      schoolYear + "(" + s.name + ")"
    } getOrElse ""

    val rows = entityDao.search(query) map { row =>
      val attrs = new JsonObject()
      attrs.add("semester", semesterLabel)
      val questionnaireId = row(0).asInstanceOf[Number].longValue()
      attrs.add("questionnaireType", questionnaires.get(questionnaireId).map(_.description).getOrElse(""))
      val avg = if (null == row(1)) 0d else row(1).asInstanceOf[Number].doubleValue()
      attrs.add("totalScore", avg * 10)
      val resource = new JsonObject()
      resource.add("id", questionnaireId.toString)
      resource.add("type", "school-eval-stats")
      resource.add("attributes", attrs)
      resource
    }
    val rs = new JsonObject()
    rs.add("data", rows)
    rs
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[DepartEvalStat]("id")
  }

  private def option(id: Int, name: String): JsonObject = {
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def currentSemesterId: Option[Int] = {
    val query = OqlBuilder.from(classOf[Semester], "semester")
      .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
    entityDao.search(query).headOption.map(_.id)
  }
}
