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
import org.openurp.base.hr.model.Teacher
import org.openurp.base.model.{Department, Semester}
import org.openurp.code.edu.model.CourseType
import org.openurp.qos.evaluation.clazz.model.{CourseEvalStat, EvaluateResult, QuestionResult}
import org.xurp.qos.evaluation.web.ws.JsonApiWS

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
    val query = OqlBuilder.from[Array[Any]](
      s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult," +
        s" ${classOf[Department].getName} department")
    query.select("department.id, department.name," +
      " sum(questionResult.score)/count(distinct evaluateResult.id), count(distinct evaluateResult.id)")
    query.where("evaluateResult.id = questionResult.result.id and evaluateResult.department.id = department.id")
    query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
    departmentId foreach { id => query.where("department.id = :departmentId", id) }
    query.groupBy("department.id, department.name")
    query.orderBy("sum(questionResult.score)/count(distinct evaluateResult.id) desc")
    val rows = entityDao.search(query) map { a =>
      val attrs = new JsonObject()
      attrs.add("departmentName", a(1))
      attrs.add("totalScore", toDouble(a(2)))
      attrs.add("times", toLong(a(3)))
      indexed("dept-" + a(0), "department-stats", attrs)
    }
    listJson(rows)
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
    val rows = entityDao.search(query).zipWithIndex map { case (a, idx) =>
      val attrs = new JsonObject()
      attrs.add("rank", idx + 1)
      attrs.add("teacherName", a(1))
      attrs.add("totalScore", toDouble(a(2)))
      attrs.add("times", toLong(a(3)))
      indexed("tea-" + a(4), "teacher-stats", attrs)
    }
    listJson(rows)
  }

  /** 课程教师统计（旧 courseTypeEvaluate：searchTypes=4 理论过滤/5 不过滤，保持历史行为）。 */
  @response
  @mapping(value = "course-type-evaluate", methods = "get")
  def courseTypeEvaluate(): Json = {
    courseTypeRows(theoryOnly = true)
  }

  @response
  @mapping(value = "course-type-evaluate-print", methods = "get")
  def courseTypeEvaluatePrint(): Json = {
    courseTypeRows(theoryOnly = true, withSchoolRank = true)
  }

  private def courseTypeRows(theoryOnly: Boolean, withSchoolRank: Boolean = false): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val crn = get("crn").filter(Strings.isNotBlank)
    val rows = perTeacherClazz(semesterId, crn, None, None)
    val filtered = if (theoryOnly) {
      rows.filter(r => r.practicalIds.get(r.clazzId) match {
        case Some(p) => !p
        case None => true
      })
    } else rows
    val jsonRows = filtered.zipWithIndex map { case (r, idx) =>
      val attrs = new JsonObject()
      if (withSchoolRank) attrs.add("schoolRank", idx + 1)
      attrs.add("rank", idx + 1)
      attrs.add("teacherName", r.teacherName)
      attrs.add("courseName", r.courseName)
      attrs.add("times", r.times)
      attrs.add("totalScore", r.totalScore)
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJson(jsonRows)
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
    val rows = perTeacherClazz(semesterId, crn, courseName, None)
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
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJson(jsonRows)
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
    val rows = perTeacherClazz(semesterId, crn, None, None)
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
      indexed(r.id, "teacher-clazz-stats", attrs)
    }
    listJson(jsonRows)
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
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("evaluateResult.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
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
      val resource = new JsonObject()
      resource.add("id", result.id.toString)
      resource.add("type", "evaluate-results")
      resource.add("attributes", attrs)
      resource
    }
    listJsonPaged(rows, datas)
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

    def questionAvg(whereTeacher: Boolean): Map[Long, (String, Double)] = {
      val query = OqlBuilder.from[Array[Any]](
        s"${classOf[EvaluateResult].getName} evaluateResult, ${classOf[QuestionResult].getName} questionResult")
      query.select("questionResult.question.id, questionResult.question.contents," +
        " sum(questionResult.score)/count(distinct evaluateResult.id)")
      query.where("evaluateResult.id = questionResult.result.id")
      query.where("evaluateResult.clazz.semester.id = :semesterId", semesterId)
      if (whereTeacher) {
        query.where("evaluateResult.teacher.id = :teacherId", teacherId)
        query.where("evaluateResult.clazz.id = :clazzId", clazzId)
      }
      query.groupBy("questionResult.question.id, questionResult.question.contents")
      entityDao.search(query).map { a =>
        (toLong(a(0)) -> (String.valueOf(a(1)), toDouble(a(2))))
      }.toMap
    }

    val teacherMap = questionAvg(whereTeacher = true)
    val schoolMap = questionAvg(whereTeacher = false)
    val rows = teacherMap.toSeq.sortBy(_._1) map { case (questionId, (contents, score)) =>
      val attrs = new JsonObject()
      attrs.add("indicatorName", contents)
      attrs.add("score", score)
      attrs.add("averageScore", schoolMap.get(questionId).map(_._2).getOrElse(0d))
      indexed("q-" + questionId, "question-stats", attrs)
    }
    listJson(rows)
  }

  // ------------------------------------------------------------------

  private case class TeacherClazzRow(id: String, teacherStaffCode: String, teacherName: String,
                                     clazzId: Long, courseName: String, crn: String, courseCode: String,
                                     teachDepartName: String, teacherDepartment: String,
                                     times: Long, totalScore: Double, practicalIds: Map[Long, Boolean])

  /** 按（教师,教学任务）聚合的通用明细（历史/课程教师/教师课程页共用）。 */
  private def perTeacherClazz(semesterId: Int, crn: Option[String], courseName: Option[String],
                              questionnaireId: Option[Long]): Seq[TeacherClazzRow] = {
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

  private def intParam(name: String): Option[Int] = {
    get(name).filter(Strings.isNotBlank).flatMap(v => Try(v.trim.toInt).toOption)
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
