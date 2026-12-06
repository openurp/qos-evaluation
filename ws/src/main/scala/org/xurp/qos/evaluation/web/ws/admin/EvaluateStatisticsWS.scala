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

import org.beangle.commons.activation.MediaTypes
import org.beangle.commons.collection.Order
import org.beangle.commons.collection.page.Page
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.data.json.JsonAPI.Context
import org.beangle.she.webmvc.QueryHelper
import org.beangle.transfer.exporter.ExcelWriter
import org.beangle.webmvc.annotation.{mapping, response}
import org.beangle.webmvc.view.{Stream, View}
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.{Department, Semester}
import org.openurp.code.edu.model.CourseType
import org.openurp.edu.clazz.model.Clazz
import org.openurp.qos.evaluation.base.model.{Indicator, Questionnaire}
import org.openurp.qos.evaluation.clazz.model.{CourseEvalStat, EvaluateResult, QuestionResult}
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import java.io.{ByteArrayInputStream, ByteArrayOutputStream}
import java.time.LocalDate
import scala.util.Try

/** 评教结果统计（旧 EvaluateStatisticsAction：学院/教师/课程教师/理论实践/历史/学生明细/教师详情）。 */
class EvaluateStatisticsWS extends JsonApiWS[CourseEvalStat] {

  /** 学院统计（旧 searchTypes=1，Index 页固定列）。 */
  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val departmentId = intParam("department.id")
    val questionnaireId = getLong("questionnaire.id")
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Department].getName} department")
    query.select("department.id, department.name," +
      " sum(questionResult.score)/count(distinct evaluateResult.id), count(distinct evaluateResult.id)")
    query.where("evaluateResult.id = questionResult.result.id and evaluateResult.department.id = department.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    departmentId foreach { id => query.where("department.id = :departmentId", id) }
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    query.groupBy("department.id, department.name")
    query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
    val questions = questionMeta(semesterId, questionnaireId, None, departmentId, None)
    val scoreMap = questionScoresByDepartment(semesterId, questionnaireId, departmentId)
    val rows = entityDao.search(query) map { a =>
      val attrs = new JsonObject()
      attrs.add("departmentName", a(1))
      attrs.add("totalScore", toDouble(a(2)))
      attrs.add("times", toLong(a(3)))
      addScores(attrs, "q_", scoreMap.getOrElse(toLong(a(0)), Map.empty))
      indexed("dept-" + a(0), "department-stats", attrs)
    }
    val avgQuery = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
    avgQuery.select("sum(questionResult.score)/count(distinct evaluateResult.id), count(distinct evaluateResult.id)")
    avgQuery.where("evaluateResult.id = questionResult.result.id")
    avgQuery.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    departmentId foreach { id => avgQuery.where("evaluateResult.department.id = :departmentId", id) }
    questionnaireId foreach { id => avgQuery.where("evaluateResult.questionnaire.id = :qid", id) }
    val totalAverage = entityDao.search(avgQuery).headOption.map(a => toDouble(a(0))).getOrElse(0d)
    val rs = listJsonWithColumns(rows, "questions", questions)
    val meta = rs.getObject("meta", new JsonObject())
    meta.add("totalAverage", totalAverage)
    rs.add("meta", meta)
    rs
  }

  /** 查询下拉项（院系/所用问卷）。 */
  @response
  @mapping(value = "options", methods = "get")
  def optionsData(): Json = {
    val rs = new JsonObject()
    val data = new JsonObject()
    val departments = entityDao.search(OqlBuilder.from(classOf[Department], "depart")
      .where("depart.teaching = :teaching", true).orderBy("depart.name"))
    data.add("departments", departments.map(d => option(d.id, d.name)))
    val questionnaires = entityDao.getAll(classOf[Questionnaire]).sortBy(_.description)
    data.add("questionnaires", questionnaires.map(q => option(q.id, q.description)))
    rs.add("data", data)
    rs
  }

  /** 教师统计（旧 teacherEvaluate）。 */
  @response
  @mapping(value = "teacher-evaluate", methods = "get")
  def teacherEvaluate(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val departmentId = intParam("department.id")
    val questionnaireId = getLong("questionnaire.id")
    val crn = get("crn").filter(Strings.isNotBlank)
    val statRows = teacherStatRows(semesterId, departmentId, questionnaireId, crn)
    val questions = questionMeta(semesterId, questionnaireId, departmentId, None, crn)
    val scoreMap = questionScoresByTeacher(semesterId, questionnaireId, departmentId, None, crn)
    val rows = statRows.zipWithIndex map { case (a, idx) =>
      val teacherId = toLong(a(4))
      val attrs = new JsonObject()
      attrs.add("rank", idx + 1)
      attrs.add("teacherId", teacherId)
      attrs.add("teacherName", a(1))
      attrs.add("totalScore", toDouble(a(2)))
      attrs.add("times", toLong(a(3)))
      addScores(attrs, "q_", scoreMap.getOrElse(teacherId, Map.empty))
      indexed("tea-" + teacherId, "teacher-stats", attrs)
    }
    listJsonWithColumns(rows, "questions", questions)
  }

  /** 课程教师统计（旧 courseTypeEvaluate：searchTypes=4 理论过滤/5 不过滤，保持历史行为）。 */
  @response
  @mapping(value = "course-type-evaluate", methods = "get")
  def courseTypeEvaluate(): Json = {
    // 旧 searchTypes=4 理论课程、5 实践课程，共用本视图
    courseTypeRows(theoryOnly = get("courseType").forall(_ != "5"))
  }

  @response
  @mapping(value = "course-type-evaluate-print", methods = "get")
  def courseTypeEvaluatePrint(): Json = {
    courseTypeRows(theoryOnly = true, withSchoolRank = true, indicatorColumns = true)
  }

  private def courseTypeRows(theoryOnly: Boolean, withSchoolRank: Boolean = false,
                             indicatorColumns: Boolean = false): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val questionnaireId = getLong("questionnaire.id")
    val teachDepartId = intParam("department.id")
    val rows = perTeacherClazz(semesterId, crn, None, questionnaireId, teachDepartId = teachDepartId)
    val filtered = if (theoryOnly) {
      rows.filter(r => r.practicalIds.get(r.clazzId) match {
        case Some(p) => !p
        case None => true
      })
    } else rows
    val columns =
      if (indicatorColumns) indicatorMeta(semesterId, questionnaireId, None, teachDepartId, crn)
      else questionMeta(semesterId, questionnaireId, None, teachDepartId, crn)
    val scoreMap =
      if (indicatorColumns) indicatorScoresByTeacherClazz(semesterId, questionnaireId, None, teachDepartId)
      else questionScoresByTeacherClazz(semesterId, questionnaireId, None, teachDepartId)
    val prefix = if (indicatorColumns) "i_" else "q_"
    val jsonRows = filtered.zipWithIndex map { case (r, idx) =>
      val attrs = new JsonObject()
      if (withSchoolRank) attrs.add("schoolRank", idx + 1)
      attrs.add("rank", idx + 1)
      attrs.add("teacherName", r.teacherName)
      attrs.add("courseName", r.courseName)
      attrs.add("times", r.times)
      attrs.add("totalScore", r.totalScore)
      addScores(attrs, prefix, scoreMap.getOrElse((r.teacherId, r.clazzId), Map.empty))
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJsonWithColumns(jsonRows, if (indicatorColumns) "indicators" else "questions", columns)
  }

  /** 评教历史（旧 evaluateHistorys 的列表化；行 id 为 semester,teacher,clazz 供详情页解析）。 */
  @response
  @mapping(value = "evaluate-historys", methods = "get")
  def evaluateHistorys(): Json = {
    historyRows(withStaffCode = true, withDepartment = true, withSchoolRank = true)
  }

  @response
  @mapping(value = "lesson-evaluate", methods = "get")
  def lessonEvaluate(): Json = {
    historyRows(withStaffCode = true, withDepartment = true, withSchoolRank = true)
  }

  @response
  @mapping(value = "lesson-evaluate-print", methods = "get")
  def lessonEvaluatePrint(): Json = {
    historyRows(withStaffCode = false, withDepartment = false, withSchoolRank = true)
  }

  @response
  @mapping(value = "lesson-evaluate-infos", methods = "get")
  def lessonEvaluateInfos(): Json = {
    historyRows(withStaffCode = true, withDepartment = true, withSchoolRank = true)
  }

  private def historyRows(withStaffCode: Boolean, withDepartment: Boolean, withSchoolRank: Boolean): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val courseName = get("courseName").filter(Strings.isNotBlank)
    val questionnaireId = getLong("questionnaire.id")
    val teachDepartId = intParam("department.id")
    val rows = perTeacherClazz(semesterId, crn, courseName, questionnaireId, teachDepartId = teachDepartId)
    val questions = questionMeta(semesterId, questionnaireId, None, teachDepartId, crn)
    val scoreMap = questionScoresByTeacherClazz(semesterId, questionnaireId, None, teachDepartId)
    val jsonRows = rows.zipWithIndex map { case (r, idx) =>
      val attrs = new JsonObject()
      if (withSchoolRank) attrs.add("schoolRank", idx + 1)
      attrs.add("rank", idx + 1)
      if (withStaffCode) attrs.add("teacherStaffCode", r.teacherStaffCode)
      attrs.add("teacherName", r.teacherName)
      attrs.add("courseName", r.courseName)
      if (withDepartment) attrs.add("teacherDepartment", r.teacherDepartment)
      attrs.add("times", r.times)
      attrs.add("totalScore", r.totalScore)
      addScores(attrs, "q_", scoreMap.getOrElse((r.teacherId, r.clazzId), Map.empty))
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJsonWithColumns(jsonRows, "questions", questions)
  }

  /** 教师课程明细（旧 clazzTeaEvaluate：含开课院系、课程序号、有效票数）。 */
  @response
  @mapping(value = "lesson-tea-evaluate", methods = "get")
  def lessonTeaEvaluate(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val questionnaireId = getLong("questionnaire.id")
    val teacherDepartId = intParam("department.id")
    val rows = perTeacherClazz(semesterId, crn, None, questionnaireId, teacherDepartId = teacherDepartId)
    val indicators = indicatorMeta(semesterId, questionnaireId, teacherDepartId, None, crn)
    val scoreMap = indicatorScoresByTeacherClazz(semesterId, questionnaireId, teacherDepartId, None)
    val jsonRows = rows.zipWithIndex map { case (r, idx) =>
      val attrs = new JsonObject()
      attrs.add("rank", idx + 1)
      attrs.add("teachDepartName", r.teachDepartName)
      attrs.add("teacherName", r.teacherName)
      attrs.add("courseName", r.courseName)
      attrs.add("crn", r.crn)
      attrs.add("courseCode", r.courseCode)
      attrs.add("validTickets", r.times)
      attrs.add("totalScore", r.totalScore)
      addScores(attrs, "i_", scoreMap.getOrElse((r.teacherId, r.clazzId), Map.empty))
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJsonWithColumns(jsonRows, "indicators", indicators)
  }

  /** 学生评教明细（旧 stuEvaluateResults）。 */
  @response
  @mapping(value = "stu-evaluate-results", methods = "get")
  def stuEvaluateResults(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val query = OqlBuilder.from(classOf[EvaluateResult], "evaluateResult")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    get("crn").filter(Strings.isNotBlank) foreach { c =>
      query.where("evaluateResult.clazz.crn = :crn", c)
    }
    get("studentCode").filter(Strings.isNotBlank) foreach { code =>
      query.where("evaluateResult.student.code = :studentCode", code)
    }
    intParam("department.id") foreach { id =>
      query.where("evaluateResult.department.id = :departmentId", id)
    }
    get("questionnaire.id").flatMap(v => Try(v.trim.toLong).toOption) foreach { id =>
      query.where("evaluateResult.questionnaire.id = :qid", id)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("evaluateResult.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val questions = questionMeta(semesterId, getLong("questionnaire.id"), None, None,
      get("crn").filter(Strings.isNotBlank))
    val resultIds = datas.map(_.id).toList
    val scoreMap: Map[Long, Map[Long, Double]] = if (resultIds.isEmpty) {
      Map.empty
    } else {
      val scoreQuery = OqlBuilder.from[Array[Any]](s"${classOf[QuestionResult].getName} questionResult")
      scoreQuery.select("questionResult.result.id, questionResult.question.id, questionResult.score")
      scoreQuery.where("questionResult.result.id in (:resultIds)", resultIds)
      val scores = scala.collection.mutable.Map[Long, scala.collection.mutable.Map[Long, Double]]()
      entityDao.search(scoreQuery).foreach { a =>
        scores.getOrElseUpdate(toLong(a(0)), scala.collection.mutable.Map())
          .update(toLong(a(1)), toDouble(a(2)))
      }
      scores.map { case (k, v) => k -> v.toMap }.toMap
    }
    val rows = datas map { result =>
      val attrs = new JsonObject()
      val clazz = result.clazz
      attrs.add("crn", if (null == clazz) "" else clazz.crn)
      attrs.add("courseCode", if (null == clazz || null == clazz.course) "" else clazz.course.code)
      attrs.add("courseName", if (null == clazz || null == clazz.course) "" else clazz.course.name)
      attrs.add("studentCode", if (null == result.student) "" else result.student.code)
      attrs.add("studentName", if (null == result.student) "" else result.student.name)
      attrs.add("studentDepartment", result.student.state.map(_.department.name).getOrElse(""))
      // 旧模型 adminclass 已从 StudentState 移除，列按历史缺失渲染为空
      attrs.add("adminClassName", "")
      attrs.add("teacherStaffCode",
        if (null == result.teacher || null == result.teacher.staff) "" else result.teacher.staff.code)
      attrs.add("teacherName", if (null == result.teacher) "" else result.teacher.name)
      attrs.add("teacherTitle", result.teacher.title.map(_.name).getOrElse(""))
      attrs.add("teacherDepartment", if (null == result.teacher || null == result.teacher.department) ""
      else result.teacher.department.name)
      addScores(attrs, "q_", scoreMap.getOrElse(result.id, Map.empty))
      val resource = new JsonObject()
      resource.add("id", result.id.toString)
      resource.add("type", "evaluate-results")
      resource.add("attributes", attrs)
      resource
    }
    listJsonPagedWithColumns(rows, datas, "questions", questions)
  }

  /** 教师单项指标详情（旧 teaEvaluateInfo；行 id 形如 semesterId,teacherId,clazzId）。 */
  @response
  @mapping(value = "tea-evaluate-info", methods = "get")
  def teaEvaluateInfo(): Json = {
    val idParts = get("id").filter(Strings.isNotBlank).map(_.split(",")).filter(_.length >= 3)
    val parsed = idParts.flatMap { parts =>
      for {
        semesterId <- Try(parts(0).trim.toInt).toOption
        teacherId <- Try(parts(1).trim.toLong).toOption
        clazzId <- Try(parts(2).trim.toLong).toOption
      } yield (semesterId, teacherId, clazzId)
    }
    if (parsed.isEmpty) return emptyList()
    val (semesterId, teacherId, clazzId) = parsed.get

    val clazz = entityDao.get(classOf[Clazz], clazzId)
    val teacher = entityDao.get(classOf[Teacher], teacherId)
    val semester = entityDao.get(classOf[Semester], semesterId)
    val teachDepart = Option(clazz).flatMap(c => Option(c.teachDepart))

    def questionAvg(scope: String): Map[Long, (String, Double)] = {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("questionResult.question.id, questionResult.question.contents," +
        " sum(questionResult.score)/count(distinct evaluateResult.id)")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      if (scope == "teacher") {
        query.where("evaluateResult.teacher.id = :teacherId", teacherId)
        query.where("evaluateResult.clazz.id = :clazzId", clazzId)
      } else if (scope == "department") {
        teachDepart foreach { d => query.where("evaluateResult.clazz.teachDepart.id = :depId", d.id) }
      }
      query.groupBy("questionResult.question.id, questionResult.question.contents")
      entityDao.search(query).map { a =>
        (toLong(a(0)) -> (String.valueOf(a(1)), toDouble(a(2))))
      }.toMap
    }

    def totalAvg(teacherClazz: Boolean, department: Boolean): Double = {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("sum(questionResult.score)/count(distinct evaluateResult.id), count(distinct evaluateResult.id)")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      if (teacherClazz) {
        query.where("evaluateResult.teacher.id = :teacherId", teacherId)
        query.where("evaluateResult.clazz.id = :clazzId", clazzId)
      } else if (department) {
        teachDepart foreach { d => query.where("evaluateResult.clazz.teachDepart.id = :depId", d.id) }
      }
      entityDao.search(query).headOption.map(a => toDouble(a(0))).getOrElse(0d)
    }

    def clazzRank(department: Boolean): (Int, Int) = {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("evaluateResult.clazz.id, sum(questionResult.score)/count(distinct evaluateResult.id)")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      if (department) {
        teachDepart foreach { d => query.where("evaluateResult.clazz.teachDepart.id = :depId", d.id) }
      }
      query.groupBy("evaluateResult.clazz.id")
      query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
      val list = entityDao.search(query)
      val idx = list.indexWhere(a => toLong(a(0)) == clazzId)
      (if (idx >= 0) idx + 1 else 0, list.size)
    }

    val teacherMap = questionAvg("teacher")
    val departmentMap = questionAvg("department")
    val schoolMap = questionAvg("school")
    val rows = teacherMap.toSeq.sortBy(_._1) map { case (questionId, (contents, score)) =>
      val attrs = new JsonObject()
      attrs.add("indicatorName", contents)
      attrs.add("score", score)
      attrs.add("departmentScore", departmentMap.get(questionId).map(_._2).getOrElse(0d))
      attrs.add("averageScore", schoolMap.get(questionId).map(_._2).getOrElse(0d))
      indexed("q-" + questionId, "question-stats", attrs)
    }
    val rs = listJsonWithColumns(rows, "questions", teacherMap.toSeq.sortBy(_._1).map { case (id, (name, _)) => id -> name })
    val meta = rs.getObject("meta", new JsonObject())
    val info = new JsonObject()
    info.add("teacherName", Option(teacher).map(_.name).getOrElse(""))
    info.add("departmentName", teachDepart.map(_.name).getOrElse(""))
    info.add("courseName", Option(clazz).flatMap(c => Option(c.course)).map(_.name).getOrElse(""))
    info.add("semesterName", Option(semester).map(s => s"${s.schoolYear}(${s.name})").getOrElse(""))
    info.add("teacherScore", totalAvg(teacherClazz = true, department = false))
    info.add("departmentScore", totalAvg(teacherClazz = false, department = true))
    info.add("schoolScore", totalAvg(teacherClazz = false, department = false))
    val schoolRank = clazzRank(department = false)
    val departmentRank = clazzRank(department = true)
    info.add("schoolRank", schoolRank._1)
    info.add("schoolCount", schoolRank._2)
    info.add("departmentRank", departmentRank._1)
    info.add("departmentCount", departmentRank._2)
    meta.add("info", info)
    rs.add("meta", meta)
    rs
  }

  /** 学院统计导出（旧 evaluateResultsExport）。 */
  @mapping(value = "export", methods = "post")
  def evaluateResultsExport(): View = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyStream("学院评教统计.xlsx")
    }
    val departmentId = intParam("department.id")
    val questionnaireId = getLong("questionnaire.id")
    val questions = questionMeta(semesterId, questionnaireId, None, departmentId, None)
    val scoreMap = questionScoresByDepartment(semesterId, questionnaireId, departmentId)
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Department].getName} department")
    query.select("department.id, department.name," +
      " sum(questionResult.score)/count(distinct evaluateResult.id), count(distinct evaluateResult.id)")
    query.where("evaluateResult.id = questionResult.result.id and evaluateResult.department.id = department.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    departmentId foreach { id => query.where("department.id = :departmentId", id) }
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    query.groupBy("department.id, department.name")
    query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
    val titles = Array[Any]("学院", "总分", "人次") ++
      questions.zipWithIndex.map { case (_, i) => s"评分${i + 1}" }
    val rows = entityDao.search(query).map { a =>
      val scores = scoreMap.getOrElse(toLong(a(0)), Map.empty)
      Array[Any](a(1), toDouble(a(2)), toLong(a(3))) ++ questions.map(q => scores.getOrElse(q._1, 0d))
    }
    excelView("学院评教统计.xlsx", semesterCaption(semesterId, "评教汇总"), titles, rows)
  }

  /** 教师统计导出（旧 evaluateTeaResultsExport）。 */
  @mapping(value = "teacher-evaluate/export", methods = "post")
  def teacherResultsExport(): View = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyStream("教师评教统计.xlsx")
    }
    val departmentId = intParam("department.id")
    val questionnaireId = getLong("questionnaire.id")
    val crn = get("crn").filter(Strings.isNotBlank)
    val questions = questionMeta(semesterId, questionnaireId, departmentId, None, crn)
    val scoreMap = questionScoresByTeacher(semesterId, questionnaireId, departmentId, None, crn)
    val titles = Array[Any]("排名", "姓名", "总分", "人次") ++
      questions.zipWithIndex.map { case (_, i) => s"评分${i + 1}" }
    val rows = teacherStatRows(semesterId, departmentId, questionnaireId, crn).zipWithIndex.map { case (a, idx) =>
      val scores = scoreMap.getOrElse(toLong(a(4)), Map.empty)
      Array[Any](idx + 1, a(1), toDouble(a(2)), toLong(a(3))) ++ questions.map(q => scores.getOrElse(q._1, 0d))
    }
    excelView("教师评教统计.xlsx", semesterCaption(semesterId, "评教汇总"), titles, rows)
  }

  /** 课程教师统计导出（旧 clazzTeaEvaluateExport / lessonTeaEvalutateExport）。 */
  @mapping(value = "lesson-tea-evaluate/export", methods = "post")
  def lessonTeaResultsExport(): View = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyStream("课程教师评教统计.xlsx")
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val questionnaireId = getLong("questionnaire.id")
    val teacherDepartId = intParam("department.id")
    val indicators = indicatorMeta(semesterId, questionnaireId, teacherDepartId, None, crn)
    val scoreMap = indicatorScoresByTeacherClazz(semesterId, questionnaireId, teacherDepartId, None)
    val titles = Array[Any]("当前排名", "开课院系", "姓名", "课程名称", "课程序号", "课程代码", "有效票数") ++
      indicators.zipWithIndex.map { case (_, i) => s"评分${i + 1}" } :+ "总评"
    val rows = perTeacherClazz(semesterId, crn, None, questionnaireId,
      teacherDepartId = teacherDepartId).zipWithIndex.map { case (r, idx) =>
      val scores = scoreMap.getOrElse((r.teacherId, r.clazzId), Map.empty)
      (Array[Any](idx + 1, r.teachDepartName, r.teacherName, r.courseName, r.crn, r.courseCode, r.times) ++
        indicators.map(i => scores.getOrElse(i._1, 0d))) :+ r.totalScore
    }
    excelView("课程教师评教统计.xlsx", semesterCaption(semesterId, "评教汇总"), titles, rows)
  }

  /** 学生评教明细导出（旧 stuEvalutateResultsExport）。 */
  @mapping(value = "stu-evaluate-results/export", methods = "post")
  def stuResultsExport(): View = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyStream("学生评教明细.xlsx")
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val questionnaireId = getLong("questionnaire.id")
    val questions = questionMeta(semesterId, questionnaireId, None, None, crn)
    val query = OqlBuilder.from(classOf[EvaluateResult], "evaluateResult")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
    get("studentCode").filter(Strings.isNotBlank) foreach { code =>
      query.where("evaluateResult.student.code = :studentCode", code)
    }
    intParam("department.id") foreach { id => query.where("evaluateResult.department.id = :departmentId", id) }
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    query.tailOrder("evaluateResult.id")
    val datas = entityDao.search(query)
    val resultIds = datas.map(_.id).toList
    val scoreMap: Map[Long, Map[Long, Double]] = if (resultIds.isEmpty) {
      Map.empty
    } else {
      val scoreQuery = OqlBuilder.from[Array[Any]](s"${classOf[QuestionResult].getName} questionResult")
      scoreQuery.select("questionResult.result.id, questionResult.question.id, questionResult.score")
      scoreQuery.where("questionResult.result.id in (:resultIds)", resultIds)
      val scores = scala.collection.mutable.Map[Long, scala.collection.mutable.Map[Long, Double]]()
      entityDao.search(scoreQuery).foreach { a =>
        scores.getOrElseUpdate(toLong(a(0)), scala.collection.mutable.Map())
          .update(toLong(a(1)), toDouble(a(2)))
      }
      scores.map { case (k, v) => k -> v.toMap }.toMap
    }
    val titles = Array[Any]("课程序号", "课程代码", "课程名称", "学生学号", "学生姓名", "学生学院", "学生班级",
      "教师工号", "教师姓名", "教师职称", "教师学院") ++
      questions.zipWithIndex.map { case (_, i) => s"评分${i + 1}" }
    val rows = datas.map { result =>
      val clazz = result.clazz
      val scores = scoreMap.getOrElse(result.id, Map.empty)
      Array[Any](
        if (null == clazz) "" else clazz.crn,
        if (null == clazz || null == clazz.course) "" else clazz.course.code,
        if (null == clazz || null == clazz.course) "" else clazz.course.name,
        if (null == result.student) "" else result.student.code,
        if (null == result.student) "" else result.student.name,
        result.student.state.map(_.department.name).getOrElse(""),
        "",
        if (null == result.teacher || null == result.teacher.staff) "" else result.teacher.staff.code,
        if (null == result.teacher) "" else result.teacher.name,
        result.teacher.title.map(_.name).getOrElse(""),
        if (null == result.teacher || null == result.teacher.department) "" else result.teacher.department.name
      ) ++ questions.map(q => scores.getOrElse(q._1, 0d))
    }
    excelView("学生评教明细.xlsx", semesterCaption(semesterId, "评教汇总"), titles, rows)
  }

  // ------------------------------------------------------------------

  private case class TeacherClazzRow(id: String, teacherId: Long, teacherStaffCode: String, teacherName: String,
                                     clazzId: Long, courseName: String, crn: String, courseCode: String,
                                     teachDepartName: String, teacherDepartment: String,
                                     times: Long, totalScore: Double, practicalIds: Map[Long, Boolean])

  /** 教师维度聚合明细（教师统计/导出共用）。 */
  private def teacherStatRows(semesterId: Int, departmentId: Option[Int],
                              questionnaireId: Option[Long], crn: Option[String]): Seq[Array[Any]] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Teacher].getName} tea")
    query.join("evaluateResult.clazz.teachers", "teach")
    query.select("tea.staff.code, tea.name, sum(questionResult.score)/count(distinct evaluateResult.id)," +
      " count(distinct evaluateResult.id), tea.id")
    query.where("teach.id = tea.id")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    departmentId foreach { id => query.where("tea.department.id = :departmentId", id) }
    crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
    query.groupBy("tea.staff.code, tea.name, tea.id")
    query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
    entityDao.search(query)
  }

  /** 按（教师,教学任务）聚合的通用明细（历史/课程教师/教师课程页共用）。 */
  private def perTeacherClazz(semesterId: Int, crn: Option[String], courseName: Option[String],
                              questionnaireId: Option[Long], teacherDepartId: Option[Int] = None,
                              teachDepartId: Option[Int] = None): Seq[TeacherClazzRow] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Teacher].getName} teacher")
    query.join("evaluateResult.clazz.teachers", "tea")
    query.select("teacher.staff.code, teacher.name, evaluateResult.clazz.id," +
      " evaluateResult.clazz.course.name, sum(questionResult.score)/count(distinct evaluateResult.id)," +
      " count(distinct evaluateResult.id), evaluateResult.clazz.crn, evaluateResult.clazz.course.code," +
      " evaluateResult.clazz.teachDepart.name, teacher.department.name, teacher.id," +
      " evaluateResult.clazz.courseType.id")
    query.where("tea.id = teacher.id")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
    courseName foreach { n => query.where("evaluateResult.clazz.course.name like :courseName", "%" + n + "%") }
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    teacherDepartId foreach { id => query.where("teacher.department.id = :teacherDepartId", id) }
    teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
    query.groupBy("teacher.staff.code, teacher.name, evaluateResult.clazz.id," +
      " evaluateResult.clazz.course.name, evaluateResult.clazz.crn, evaluateResult.clazz.course.code," +
      " evaluateResult.clazz.teachDepart.name, teacher.department.name, teacher.id," +
      " evaluateResult.clazz.courseType.id")
    query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
    // CourseType.practical 为计算属性（非映射列），取回后在内存中判定
    val practicalById = entityDao.getAll(classOf[CourseType]).map(t => (t.id, t.practical)).toMap
    val rows = entityDao.search(query) map { a =>
      val clazzId = toLong(a(2))
      val courseTypeId = toLong(a(11))
      TeacherClazzRow(
        id = s"$semesterId,${toLong(a(10))},$clazzId",
        teacherId = toLong(a(10)),
        teacherStaffCode = String.valueOf(a(0)),
        teacherName = String.valueOf(a(1)),
        clazzId = clazzId,
        courseName = String.valueOf(a(3)),
        crn = String.valueOf(a(6)),
        courseCode = String.valueOf(a(7)),
        teachDepartName = String.valueOf(a(8)),
        teacherDepartment = String.valueOf(a(9)),
        times = toLong(a(5)),
        totalScore = toDouble(a(4)),
        practicalIds = Map(clazzId -> practicalById.getOrElse(courseTypeId.toInt, false)))
    }
    rows
  }

  /** 统计明细的动态问题列：有问卷时沿用问卷题目，否则从结果中反查。 */
  private def questionMeta(semesterId: Int, questionnaireId: Option[Long],
                           teacherDepartId: Option[Int], teachDepartId: Option[Int],
                           crn: Option[String]): Seq[(Long, String)] = {
    val fromQuestionnaire: Seq[(Long, String)] = questionnaireId.flatMap(id => Option(entityDao.get(classOf[Questionnaire], id)))
      .map(_.questions.sortBy(_.priority).map(q => q.id -> q.contents).toVector).getOrElse(Vector.empty)
    if (fromQuestionnaire.nonEmpty) {
      fromQuestionnaire
    } else {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("distinct questionResult.question.id, questionResult.question.contents, questionResult.question.priority")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      if (teacherDepartId.nonEmpty) {
        query.join("evaluateResult.clazz.teachers", "teacher")
        query.where("teacher.department.id = :teacherDepartId", teacherDepartId.get)
      }
      teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
      crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
      query.orderBy("questionResult.question.priority")
      entityDao.search(query).map(a => toLong(a(0)) -> String.valueOf(a(1)))
    }
  }

  /** 教师维度的逐题平均分。 */
  private def questionScoresByTeacher(semesterId: Int, questionnaireId: Option[Long],
                                      teacherDepartId: Option[Int], teachDepartId: Option[Int],
                                      crn: Option[String]): Map[Long, Map[Long, Double]] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Teacher].getName} tea")
    query.join("evaluateResult.clazz.teachers", "teach")
    query.select("tea.id, questionResult.question.id," +
      " sum(questionResult.score)/count(distinct evaluateResult.id)")
    query.where("teach.id = tea.id")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    teacherDepartId foreach { id => query.where("tea.department.id = :teacherDepartId", id) }
    teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
    crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
    query.groupBy("tea.id, questionResult.question.id")
    val result = scala.collection.mutable.Map[Long, scala.collection.mutable.Map[Long, Double]]()
    entityDao.search(query).foreach { a =>
      val teacherId = toLong(a(0))
      val questionId = toLong(a(1))
      result.getOrElseUpdate(teacherId, scala.collection.mutable.Map()).update(questionId, toDouble(a(2)))
    }
    result.map { case (k, v) => k -> v.toMap }.toMap
  }

  /** （教师,教学任务）维度的逐题平均分。 */
  private def questionScoresByTeacherClazz(semesterId: Int, questionnaireId: Option[Long],
                                           teacherDepartId: Option[Int],
                                           teachDepartId: Option[Int]): Map[(Long, Long), Map[Long, Double]] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Teacher].getName} tea")
    query.join("evaluateResult.clazz.teachers", "teach")
    query.select("tea.id, evaluateResult.clazz.id, questionResult.question.id," +
      " sum(questionResult.score)/count(distinct evaluateResult.id)")
    query.where("teach.id = tea.id")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    teacherDepartId foreach { id => query.where("tea.department.id = :teacherDepartId", id) }
    teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
    query.groupBy("tea.id, evaluateResult.clazz.id, questionResult.question.id")
    val result = scala.collection.mutable.Map[(Long, Long), scala.collection.mutable.Map[Long, Double]]()
    entityDao.search(query).foreach { a =>
      val key = (toLong(a(0)), toLong(a(1)))
      val questionId = toLong(a(2))
      result.getOrElseUpdate(key, scala.collection.mutable.Map()).update(questionId, toDouble(a(3)))
    }
    result.map { case (k, v) => k -> v.toMap }.toMap
  }

  /** 开课院系维度的逐题平均分（学院统计/导出共用）。 */
  private def questionScoresByDepartment(semesterId: Int, questionnaireId: Option[Long],
                                         departmentId: Option[Int]): Map[Long, Map[Long, Double]] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
    query.select("evaluateResult.department.id, questionResult.question.id," +
      " sum(questionResult.score)/count(distinct evaluateResult.id)")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    departmentId foreach { id => query.where("evaluateResult.department.id = :departmentId", id) }
    query.groupBy("evaluateResult.department.id, questionResult.question.id")
    val result = scala.collection.mutable.Map[Long, scala.collection.mutable.Map[Long, Double]]()
    entityDao.search(query).foreach { a =>
      val departmentId = toLong(a(0))
      val questionId = toLong(a(1))
      result.getOrElseUpdate(departmentId, scala.collection.mutable.Map()).update(questionId, toDouble(a(2)))
    }
    result.map { case (k, v) => k -> v.toMap }.toMap
  }

  /** 指标列：有问卷时取问卷题目的指标，否则从结果中反查。 */
  private def indicatorMeta(semesterId: Int, questionnaireId: Option[Long],
                            teacherDepartId: Option[Int], teachDepartId: Option[Int],
                            crn: Option[String]): Seq[(Long, String)] = {
    val fromQuestionnaire: Seq[(Long, String)] = questionnaireId.flatMap(id => Option(entityDao.get(classOf[Questionnaire], id)))
      .map(_.questions.map(_.indicator).filter(null != _).distinctBy(_.id).sortBy(_.code)
        .map(i => i.id -> i.name).toVector).getOrElse(Vector.empty)
    if (fromQuestionnaire.nonEmpty) {
      fromQuestionnaire
    } else {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("distinct questionResult.question.indicator.id, questionResult.question.indicator.name," +
        " questionResult.question.indicator.code")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      query.where("questionResult.question.indicator.id is not null")
      if (teacherDepartId.nonEmpty) {
        query.join("evaluateResult.clazz.teachers", "teacher")
        query.where("teacher.department.id = :teacherDepartId", teacherDepartId.get)
      }
      teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
      crn foreach { c => query.where("evaluateResult.clazz.crn = :crn", c) }
      query.orderBy("questionResult.question.indicator.code")
      entityDao.search(query).map(a => toLong(a(0)) -> String.valueOf(a(1)))
    }
  }

  /** （教师,教学任务）维度的逐指标平均分。 */
  private def indicatorScoresByTeacherClazz(semesterId: Int, questionnaireId: Option[Long],
                                            teacherDepartId: Option[Int],
                                            teachDepartId: Option[Int]): Map[(Long, Long), Map[Long, Double]] = {
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Teacher].getName} tea")
    query.join("evaluateResult.clazz.teachers", "teach")
    query.select("tea.id, evaluateResult.clazz.id, questionResult.question.indicator.id," +
      " sum(questionResult.score)/count(distinct evaluateResult.id)")
    query.where("teach.id = tea.id")
    query.where("evaluateResult.id = questionResult.result.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    questionnaireId foreach { id => query.where("evaluateResult.questionnaire.id = :qid", id) }
    teacherDepartId foreach { id => query.where("tea.department.id = :teacherDepartId", id) }
    teachDepartId foreach { id => query.where("evaluateResult.clazz.teachDepart.id = :teachDepartId", id) }
    query.where("questionResult.question.indicator.id is not null")
    query.groupBy("tea.id, evaluateResult.clazz.id, questionResult.question.indicator.id")
    val result = scala.collection.mutable.Map[(Long, Long), scala.collection.mutable.Map[Long, Double]]()
    entityDao.search(query).foreach { a =>
      val key = (toLong(a(0)), toLong(a(1)))
      val indicatorId = toLong(a(2))
      result.getOrElseUpdate(key, scala.collection.mutable.Map()).update(indicatorId, toDouble(a(3)))
    }
    result.map { case (k, v) => k -> v.toMap }.toMap
  }

  private def addScores(attrs: JsonObject, prefix: String, scores: Map[Long, Double]): Unit = {
    scores.foreach { case (id, value) => attrs.add(prefix + id, value) }
  }

  private def listJsonWithColumns(rows: Iterable[JsonObject], key: String,
                                  columns: Seq[(Long, String)]): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    val meta = new JsonObject()
    val arr = new JsonArray()
    columns.foreach { case (id, name) =>
      val o = new JsonObject()
      o.add("id", id.toString)
      o.add("name", name)
      o.add("contents", name)
      arr.add(o)
    }
    meta.add(key, arr)
    rs.add("meta", meta)
    rs
  }

  private def indexed(id: String, typ: String, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id)
    resource.add("type", typ)
    resource.add("attributes", attrs)
    resource
  }

  private def listJson(rows: Iterable[JsonObject]): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    rs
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

  private def listJsonPagedWithColumns(rows: Iterable[JsonObject], datas: Seq[?],
                                       key: String, columns: Seq[(Long, String)]): JsonObject = {
    val rs = new JsonObject()
    rs.add("data", rows)
    val meta = new JsonObject()
    val arr = new JsonArray()
    columns.foreach { case (id, name) =>
      val o = new JsonObject()
      o.add("id", id.toString)
      o.add("name", name)
      o.add("contents", name)
      arr.add(o)
    }
    meta.add(key, arr)
    datas match {
      case p: Page[?] =>
        val page = new JsonObject()
        meta.add("page", page)
        page.add("number", p.pageIndex)
        page.add("size", QueryHelper.pageLimit.pageSize)
        page.add("total", p.totalItems)
      case _ =>
    }
    rs.add("meta", meta)
    rs
  }

  private def emptyList(): Json = listJson(Iterable.empty)

  private def toDouble(v: Any): Double = v match {
    case null => 0d
    case n: Number => n.doubleValue()
    case other => Try(other.toString.toDouble).getOrElse(0d)
  }

  private def toLong(v: Any): Long = v match {
    case null => 0L
    case n: Number => n.longValue()
    case other => Try(other.toString.toLong).getOrElse(0L)
  }

  private def semesterCaption(semesterId: Int, suffix: String): String = {
    Option(entityDao.get(classOf[Semester], semesterId))
      .map(s => s"${s.schoolYear}(${s.name}) $suffix").getOrElse(suffix)
  }

  private def excelView(fileName: String, caption: String,
                        titles: Array[Any], rows: Iterable[Array[Any]]): View = {
    val out = new ByteArrayOutputStream()
    val writer = new ExcelWriter(out)
    try {
      writer.writeHeader(Some(caption), titles.map(_.toString))
      rows.foreach(row => writer.write(row))
    } finally {
      writer.close()
    }
    val bytes = out.toByteArray
    Stream(new ByteArrayInputStream(bytes),
      MediaTypes.as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
      fileName, Some(bytes.length.toLong))
  }

  private def emptyStream(fileName: String): View = {
    Stream(new ByteArrayInputStream(Array.emptyByteArray),
      MediaTypes.as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
      fileName, Some(0L))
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

  /** 旧 search 要求 semester.id，缺失时回落到当前学期。 */
  private def requiredSemesterId: Option[Int] = {
    intParam("semester.id").orElse {
      val query = OqlBuilder.from(classOf[Semester], "semester")
        .where(":now between semester.beginOn and semester.endOn", LocalDate.now)
      entityDao.search(query).headOption.map(_.id)
    }
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }
}
