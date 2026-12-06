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
import org.beangle.webmvc.view.View
import org.openurp.base.edu.model.CourseLevel
import org.openurp.base.model.{Department, Semester}
import org.openurp.code.edu.model.EducationLevel
import org.openurp.edu.clazz.model.CourseTaker
import org.openurp.qos.evaluation.base.model.Questionnaire
import org.openurp.qos.evaluation.clazz.model.{CourseEvalStat, CourseQuestionStat}
import org.xurp.qos.evaluation.web.ws.{ExcelExportSupport, JsonApiWS}

import scala.util.Try

/** 评教统计结果：列表、详情、课程详细列表（旧 EvaluateResultStatAction + questionnaireStat FTL 语义）。 */
class EvaluateResultStatWS extends JsonApiWS[CourseEvalStat] with ExcelExportSupport {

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
    // 培养层次：课程可对应多个层次（CourseLevel），用子查询过滤。
    // 不能直接写 course.levels.level.id：Course.levels 是 ArrayBuffer，OQL 解析隐式连接会失败。
    intParam("questionnaireStat.course.levels.level.id").orElse(intParam("questionnaireStat.course.level.id"))
      .orElse(intParam("questionnaireStat.education.id")) foreach { levelId =>
        query.where("questionnaireStat.course.id in (select cl.course.id from " + classOf[CourseLevel].getName +
          " cl where cl.level.id = :levelId)", levelId)
      }
    // 问卷类型：统计记录不含问卷字段，按该问卷包含的题目反查
    getLong("questionnaire.id").orElse(getLong("questionnaireStat.questionnaire.id"))
      .orElse(getLong("tutorDepartmentStat.questionnaire.id")) foreach { qid =>
        val questionnaire = entityDao.get(classOf[Questionnaire], qid)
        if (null == questionnaire || questionnaire.questions.isEmpty) {
          query.where("1 = 0")
        } else {
          query.where("exists (from " + classOf[CourseQuestionStat].getName +
            " qs where qs.stat = questionnaireStat and qs.question.id in (:questionIds))",
            questionnaire.questions.map(_.id).toList)
        }
      }
    // 旧 FTL 支持多学期（semesterIds），单学期由 populateConditions 处理
    get("semesterIds").filter(Strings.isNotBlank) foreach { value =>
      val ids = Strings.splitToInt(value)
      if (ids.nonEmpty) query.where("questionnaireStat.semester.id in (:semesterIds)", ids)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("questionnaireStat.id")
    // 回收率下限无法直接译为 OQL（选课人数是派生值），命中时在内存中过滤后再分页。
    val regainLower = get("regainLower").filter(Strings.isNotBlank)
      .flatMap(v => Try(v.trim.toDouble).toOption).filter(v => v > 0 && v <= 1)
    if (regainLower.isEmpty) {
      query.limit(getPageLimit)
      val datas = entityDao.search(query)
      val rows = datas map { stat => rowResource(stat, rowAttrs(stat)) }
      listJson(rows, datas)
    } else {
      val threshold = regainLower.get
      val matched = entityDao.search(query).filter(stat => regainRate(stat) >= threshold)
      val limit = getPageLimit
      val from = (limit.pageIndex - 1) * limit.pageSize
      val pageRows = matched.slice(from, from + limit.pageSize)
      val rows = pageRows map { stat => rowResource(stat, rowAttrs(stat)) }
      listJsonPaged(rows, matched.size, limit.pageIndex, limit.pageSize)
    }
  }

  /** 查询下拉项（开课院系/教师院系/培养层次/问卷类型）。 */
  @response
  @mapping(value = "options", methods = "get")
  def optionsData(): Json = {
    val rs = new JsonObject()
    val data = new JsonObject()
    val departments = entityDao.search(
      OqlBuilder.from(classOf[Department], "depart").where("depart.teaching = :teaching", true)
        .orderBy("depart.name"))
    data.add("departments", departments.map(d => option(d.id, d.name)))
    val educations = entityDao.getAll(classOf[EducationLevel]).sortBy(_.name)
    data.add("educations", educations.map(e => option(e.id, e.name)))
    val questionnaires = entityDao.getAll(classOf[Questionnaire]).sortBy(_.description)
    data.add("questionnaires", questionnaires.map(q => option(q.id, q.description)))
    rs.add("data", data)
    rs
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

  /** 课程详细列表导出（旧 evaluateResultStat/detailEvaluateResult 的“导出详细”）。 */
  @mapping(value = "detail-evaluate-result/export", methods = "post")
  def detailEvaluateResultExport(): View = {
    val id = getLong("id").orElse(getLong("questionnaireStatId")) match {
      case Some(value) => value
      case None => return emptyExcel("课程详细列表.xlsx")
    }
    val stat = entityDao.get(classOf[CourseEvalStat], id)
    if (null == stat) return emptyExcel("课程详细列表.xlsx")

    val release = enrolledCount(stat)
    val options = stat.questionStats.flatMap(_.optionStats.map(_.option)).distinct
      .sortBy(o => -o.proportion)
    val titles = Seq[Any]("选课号", "教师", "院系", "职称", "总分", "下发", "回收", "有效",
      "问题内容", "选A", "选B", "选C", "选D", "选E", "均值")
    val summary = Seq[Any](
      stat.crn.getOrElse(""),
      if (null == stat.teacher) "" else stat.teacher.name,
      if (null == stat.teachDepart) "" else stat.teachDepart.name,
      if (null == stat.teacher || stat.teacher.title.isEmpty) "" else stat.teacher.title.get.name,
      stat.score,
      release,
      stat.tickets,
      stat.tickets)
    val rows = stat.questionStats.filter(q => null == q.question || !q.question.addition).map { questionStat =>
      summary ++ Seq[Any](
        if (null == questionStat.question) "" else questionStat.question.contents) ++
        (0 until 5).map { idx =>
          options.lift(idx).flatMap(o => questionStat.optionStats.find(_.option.id == o.id))
            .map(_.amount).getOrElse("")
        } :+ questionStat.score
    }
    val caption = "课程详细列表 " + (if (null == stat.course) "" else stat.course.name)
    excelView("课程详细列表.xlsx", caption, titles, rows)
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

  /** 回收率 = 有效票数 / 选课人数。 */
  private def regainRate(stat: CourseEvalStat): Double = {
    val release = enrolledCount(stat)
    if (release <= 0) 0d else stat.tickets.toDouble / release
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
  }

  private def option(id: Number, name: String): JsonObject = {
    val o = new JsonObject()
    o.add("id", id)
    o.add("name", name)
    o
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

  private def listJsonPaged(rows: Iterable[JsonObject], total: Int, number: Int, size: Int): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    val meta = new JsonObject()
    val page = new JsonObject()
    rs.add("meta", meta)
    meta.add("page", page)
    page.add("number", number)
    page.add("size", size)
    page.add("total", total)
    rs
  }
}
