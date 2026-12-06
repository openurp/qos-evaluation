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
import org.openurp.base.model.{Department, Project, Semester}
import org.openurp.code.edu.model.CourseCategory
import org.openurp.edu.clazz.model.{Clazz, CourseTaker}
import org.openurp.qos.evaluation.base.model.{AssessGrade, Indicator, Question}
import org.openurp.qos.evaluation.clazz.model._
import org.openurp.starter.web.support.ProjectSupport
import org.xurp.qos.evaluation.web.ws.{ExcelExportSupport, JsonApiWS}

import java.time.Instant
import java.time.LocalDate
import scala.collection.mutable
import scala.util.Try

/** 课程评教统计：列表、统计初始化、档次分布、历史与明细（旧 CourseEvalStatAction）。 */
class CourseEvalStatWS extends JsonApiWS[CourseEvalStat] with ProjectSupport with ExcelExportSupport {

  private val bucketKeys = Array("good", "better", "medium", "poor", "worst")

  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "courseEvalStat")
    populateConditions(query)
    requiredSemesterId foreach { id => query.where("courseEvalStat.semester.id = :semesterId", id) }
    intParam("department.id").orElse(intParam("courseEvalStat.clazz.teachDepart.id")) foreach { id =>
      query.where("courseEvalStat.teachDepart.id = :teachDepartId", id)
    }
    // 视图传 courseEvalStat.clazz.crn / courseEvalStat.clazz.course.*，模型字段为 crn/course
    get("courseEvalStat.clazz.crn").filter(Strings.isNotBlank) foreach { crn =>
      query.where("courseEvalStat.crn = :crn", crn)
    }
    get("courseEvalStat.clazz.course.code").filter(Strings.isNotBlank) foreach { code =>
      query.where("courseEvalStat.course.code = :courseCode", code)
    }
    get("courseEvalStat.clazz.course.name").filter(Strings.isNotBlank) foreach { name =>
      query.where("courseEvalStat.course.name = :courseName", name)
    }
    get(Order.OrderStr).orElse(get("sort")) foreach { order => query.orderBy(order) }
    query.tailOrder("courseEvalStat.id")
    query.limit(getPageLimit)

    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("teachDepartShortName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      attrs.add("teacherStaffCode", if (null == stat.teacher || null == stat.teacher.staff) "" else stat.teacher.staff.code)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("score", stat.score)
      attrs.add("schoolRank", stat.schoolRank)
      attrs.add("departRank", stat.departRank)
      rowResource(stat.id, attrs)
    }
    listJsonPaged(rows, datas)
  }

  /** 统计评教结果（旧 stat()：先清后算，写入题目/指标/选项统计与排名）。 */
  @response
  @mapping(value = "stat-home", methods = "post")
  def statHome(): JsonObject = {
    val semesterId = intParam("semester.id").orElse(requiredSemesterId)
    if (semesterId.isEmpty) return message("当前学期不存在")
    if (assessGrades.isEmpty) return message("请先配置评价档次（评价标准）")
    val sid = semesterId.get
    val project = getProject
    statInternal(sid, project)
    message("统计成功")
  }

  /** 初始化有效值（旧 setValid 在 HEAD 为空实现，保留回执）。 */
  @response
  @mapping(value = "init-valid-home", methods = "post")
  def initValidHome(): JsonObject = {
    message("保存成功")
  }

  /** 院系评教统计（旧 departmentChoiceConfig：按院系统计总分与档次分布）。 */
  @response
  @mapping(value = "department-choice-config", methods = "get")
  def departmentChoiceConfig(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val gradeBuckets = gradeRanges
    val totalQuery = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
    totalQuery.select("stat.teachDepart.id, count(stat.teacher.id)")
    totalQuery.where("stat.semester.id = :semesterId", semesterId)
    totalQuery.groupBy("stat.teachDepart.id")
    val totals = entityDao.search(totalQuery).map(a => (toInt(a(0)) -> toLong(a(1)))).toMap
    val buckets = bucketCounts("stat.teachDepart.id", "stat", Map("stat.semester.id" -> semesterId), gradeBuckets)
    val departs = departmentMap
    val rows = totals.toSeq.sortBy(_._1) map { case (departId, total) =>
      val attrs = new JsonObject()
      attrs.add("departmentName", departs.get(departId).map(_.name).getOrElse(""))
      attrs.add("total", total)
      val counts = buckets.getOrElse(departId.toString, Map.empty)
      bucketKeys.foreach { key =>
        val count = counts.getOrElse(key, 0)
        attrs.add(key, count)
        attrs.add(s"${key}Ratio", if (total == 0) 0d else round2(count * 100.0 / total))
      }
      indexed("dep-" + departId, "department-stats", attrs)
    }
    putGradeMeta(listJson(rows))
  }

  /** 分项评教汇总（旧 collegeGroupItemInfo：按指标统计档次分布）。 */
  @response
  @mapping(value = "college-group-item-info", methods = "get")
  def collegeGroupItemInfo(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val (totals, buckets) = indicatorBucketData(semesterId, None)
    val indicators = entityDao.getAll(classOf[Indicator]).map(i => (i.id, i)).toMap
    val rows = totals.toSeq.sortBy(_._1) map { case (indicatorId, total) =>
      val attrs = new JsonObject()
      val name = indicators.get(indicatorId).map(_.name).getOrElse("")
      attrs.add("indicatorName", name)
      attrs.add("item", name)
      attrs.add("rowType", "")
      attrs.add("total", total)
      val counts = buckets.getOrElse(indicatorId, Map.empty)
      bucketKeys.foreach(key => attrs.add(key, counts.getOrElse(key, 0)))
      indexed("ind-" + indicatorId, "indicator-stats", attrs)
    }
    putGradeMeta(listJson(rows))
  }

  @response
  @mapping(value = "department-group-item-info", methods = "get")
  def departmentGroupItemInfo(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val departId = intParam("department.id")
    if (departId.isEmpty) return putGradeMeta(listJson(Iterable.empty))
    val (deptTotals, deptBuckets) = indicatorBucketData(semesterId, departId)
    val (_, schoolBuckets) = indicatorBucketData(semesterId, None)
    val indicators = entityDao.getAll(classOf[Indicator]).map(i => (i.id, i)).toMap
    val rows = deptTotals.toSeq.sortBy(_._1).flatMap { case (indicatorId, _) =>
      val name = indicators.get(indicatorId).map(_.name).getOrElse("")
      val dept = deptBuckets.getOrElse(indicatorId, Map.empty)
      val school = schoolBuckets.getOrElse(indicatorId, Map.empty)
      def sumOf(values: Map[String, Int]): Int = bucketKeys.map(k => values.getOrElse(k, 0)).sum
      def line(item: String, rowType: String, values: Map[String, Int], total: Int): JsonObject = {
        val attrs = new JsonObject()
        attrs.add("indicatorName", name)
        attrs.add("item", item)
        attrs.add("rowType", rowType)
        attrs.add("total", total)
        bucketKeys.foreach { key =>
          val count = values.getOrElse(key, 0)
          val value: Any = rowType match {
            case "人次" => count.toLong
            case _ => if (total == 0) 0d else round2(count * 100.0 / total)
          }
          attrs.add(key, value)
        }
        indexed(s"ind-$indicatorId-${rowType.hashCode}", "indicator-stats", attrs)
      }
      val deptTotal = sumOf(dept)
      val schoolTotal = sumOf(school)
      Seq(
        line(s"$name（${deptTotal}分）", "人次", dept, deptTotal),
        line("", "学院比例（%）", dept, deptTotal),
        line("", "学校比例（%）", school, schoolTotal),
      )
    }
    putGradeMeta(listJson(rows))
  }

  private def indicatorBucketData(semesterId: Int, departId: Option[Int]): (Map[Long, Long], Map[Long, Map[String, Int]]) = {
    val totalsQuery = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
    totalsQuery.join("stat.indicatorStats", "indicatorStat")
    totalsQuery.select("indicatorStat.indicator.id, count(stat.teacher.id)")
    totalsQuery.where("stat.semester.id = :semesterId", semesterId)
    departId foreach { id => totalsQuery.where("stat.teachDepart.id = :departId", id) }
    totalsQuery.groupBy("indicatorStat.indicator.id")
    val totals = entityDao.search(totalsQuery).map(a => (toLong(a(0)) -> toLong(a(1)))).toMap

    val bucketMap = mutable.Map.empty[Long, Map[String, Int]]
    gradeRanges.zipWithIndex foreach { case ((minScore, maxScore), idx) =>
      val query = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
      query.join("stat.indicatorStats", "indicatorStat")
      query.select("indicatorStat.indicator.id, count(stat.teacher.id)")
      query.where("stat.semester.id = :semesterId", semesterId)
      departId foreach { id => query.where("stat.teachDepart.id = :departId", id) }
      query.where(s"indicatorStat.score >= $minScore and indicatorStat.score < $maxScore")
      query.groupBy("indicatorStat.indicator.id")
      entityDao.search(query) foreach { a =>
        val key = toLong(a(0))
        val inner = bucketMap.getOrElse(key, Map.empty) + (bucketKeys(idx) -> toInt(a(1)))
        bucketMap.put(key, inner)
      }
    }
    (totals, bucketMap.toMap)
  }

  /** 院系课程评教明细（旧 DepartmentGroupScoreInfo 语义）。 */
  @response
  @mapping(value = "department-group-score-info", methods = "get")
  def departmentGroupScoreInfo(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    get("department.id").flatMap(v => Try(v.toInt).toOption) foreach { id =>
      query.where("stat.teachDepart.id = :departId", id)
    }
    query.orderBy("stat.score desc")
    val datas = entityDao.search(query)
    val indicators = entityDao.getAll(classOf[Indicator]).sortBy(i => Option(i.code).getOrElse(""))
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("seqNo", stat.crn.getOrElse(""))
      attrs.add("departmentName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("courseCode", if (null == stat.course) "" else stat.course.code)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("stdCount", enrolledCount(stat))
      attrs.add("validTickets", stat.tickets)
      val scoreById = stat.indicatorStats.map(is => (is.indicator.id -> is.score)).toMap
      indicators.foreach { indicator =>
        attrs.add(s"indicator_${indicator.id}", scoreById.getOrElse(indicator.id, 0d))
      }
      attrs.add("total", round2(stat.score))
      indexed(stat.id, "course-eval-stats", attrs)
    }
    val rs = listJsonPaged(rows, datas)
    val meta = rs.getObject("meta", new JsonObject())
    val indicatorMeta = new JsonArray()
    indicators.foreach { indicator =>
      val item = new JsonObject()
      item.add("key", s"indicator_${indicator.id}")
      item.add("name", indicator.name)
      indicatorMeta.add(item)
    }
    meta.add("indicators", indicatorMeta)
    rs.add("meta", meta)
    rs
  }

  /** 院系历史评教（旧 depHistoryStat：按学期的平均分与档次人次/比例）。 */
  @response
  @mapping(value = "department-history", methods = "get")
  def departmentHistory(): Json = {
    val departId = intParam("department.id").getOrElse(20)
    semesterSeriesRows(Some(departId))
  }

  /** 全校历史评教统计（旧 historyCollegeStat）。 */
  @response
  @mapping(value = "history-college-stat", methods = "get")
  def historyCollegeStat(): Json = {
    semesterSeriesRows(None)
  }

  @response
  @mapping(value = "dep-history-stat", methods = "get")
  def depHistoryStat(): Json = {
    semesterSeriesRows(Some(intParam("department.id").getOrElse(20)))
  }

  private def semesterSeriesRows(departId: Option[Int]): Json = {
    val gradeBuckets = gradeRanges
    val semesters = entityDao.search(OqlBuilder.from(classOf[Semester], "semester")
      .where("semester.beginOn <= :today", LocalDate.now))
    val semesterMap = semesters.map(s => (s.id, s)).toMap

    val avgQuery = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
    avgQuery.select("stat.semester.id, avg(stat.score), count(stat.id)")
    departId foreach { id => avgQuery.where("stat.teachDepart.id = :departId", id) }
    avgQuery.groupBy("stat.semester.id")
    val avgs = entityDao.search(avgQuery).map { a =>
      (toInt(a(0)) -> (toDouble(a(1)), toLong(a(2))))
    }.toMap

    val bucketMap = mutable.Map.empty[Int, Map[String, Int]]
    gradeBuckets.zipWithIndex foreach { case ((minScore, maxScore), idx) =>
      val query = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, "stat")
      query.select("stat.semester.id, count(stat.id)")
      departId foreach { id => query.where("stat.teachDepart.id = :departId", id) }
      query.where(s"stat.score >= $minScore and stat.score < $maxScore")
      query.groupBy("stat.semester.id")
      entityDao.search(query) foreach { a =>
        val key = toInt(a(0))
        bucketMap.put(key, bucketMap.getOrElse(key, Map.empty) + (bucketKeys(idx) -> toInt(a(1))))
      }
    }

    val rows = avgs.toSeq.sortBy(_._1) map { case (sid, (avg, count)) =>
      val attrs = new JsonObject()
      val semester = semesterMap.get(sid)
      attrs.add("semester", semester.map(s => (if (null == s.year) s.code else s.year.name) + " " + s.name).getOrElse(""))
      attrs.add("time", semester.map(_.code).getOrElse(""))
      attrs.add("avgDepart", round2(avg))
      attrs.add("avgCollege", round2(avg))
      attrs.add("total", count)
      val bm = bucketMap.getOrElse(sid, Map.empty)
      bucketKeys.foreach { k =>
        val c = bm.getOrElse(k, 0)
        attrs.add(s"${k}CountDepart", c)
        attrs.add(s"${k}CountCollege", c)
        attrs.add(s"${k}RatioDepart", if (count == 0) 0 else math.round(c * 1000.0 / count) / 10.0)
        attrs.add(s"${k}RatioCollege", if (count == 0) 0 else math.round(c * 1000.0 / count) / 10.0)
        attrs.add(k, c)
      }
      bucketKeys.foreach(k => if (!bm.contains(k)) attrs.add(k, 0))
      indexed("sem-" + sid, "semester-stats", attrs)
    }
    val rs = putGradeMeta(listJson(rows))
    departId.foreach { id =>
      Option(entityDao.get(classOf[Department], id)).foreach { department =>
        val meta = rs.getObject("meta", new JsonObject())
        meta.add("departmentName", department.name)
        rs.add("meta", meta)
      }
    }
    rs
  }

  /** 院系历史明细（旧 DepartmentHistoryDetail 语义：单学期院系内教师任务）。 */
  @response
  @mapping(value = "department-history-detail", methods = "get")
  def departmentHistoryDetail(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val departId = intParam("department.id")
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    departId foreach { id => query.where("stat.teachDepart.id = :departId", id) }
    query.orderBy("stat.score desc")
    val datas = entityDao.search(query)
    val schoolQuery = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    schoolQuery.where("stat.semester.id = :semesterId", semesterId)
    val schoolDatas = entityDao.search(schoolQuery)
    val scoreColumns = (datas.map(_.questionStats.size) ++ schoolDatas.map(_.questionStats.size)).maxOption.getOrElse(0)
    val rows = datas.zipWithIndex map { case (stat, idx) =>
      val attrs = new JsonObject()
      attrs.add("departRank", if (stat.departRank != 0) stat.departRank else idx + 1)
      attrs.add("schoolRank", if (stat.schoolRank != 0) stat.schoolRank else idx + 1)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("validTickets", stat.tickets)
      questionScores(stat).zipWithIndex.foreach { case (v, i) => attrs.add(s"score${i + 1}", v) }
      attrs.add("total", round2(stat.score))
      indexed(stat.id, "course-eval-stats", attrs)
    }
    val rs = listJsonPaged(rows, datas)
    val meta = rs.getObject("meta", new JsonObject())
    meta.add("scoreColumns", scoreColumns)
    val summary = new JsonObject()
    putNumberArray(summary, "department", averageQuestionScores(datas, scoreColumns))
    putNumberArray(summary, "school", averageQuestionScores(schoolDatas, scoreColumns))
    meta.add("summary", summary)
    departId.foreach { id =>
      Option(entityDao.get(classOf[Department], id)).foreach(d => meta.add("departmentName", d.name))
    }
    rs.add("meta", meta)
    rs
  }

  /** 问卷评教全校统计（旧 questionnaireCollege FTL 语义）。 */
  @response
  @mapping(value = "questionnaire-college", methods = "get")
  def questionnaireCollege(): Json = {
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    requiredSemesterId foreach { id => query.where("stat.semester.id = :semesterId", id) }
    query.orderBy("stat.score desc")
    val datas = entityDao.search(query)
    val scoreColumns = datas.map(_.questionStats.size).maxOption.getOrElse(0)
    val rows = datas.zipWithIndex map { case (stat, idx) =>
      val attrs = new JsonObject()
      attrs.add("schoolRank", idx + 1)
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("validTickets", stat.tickets)
      attrs.add("departmentName", if (null == stat.teacherDepart) "" else stat.teacherDepart.name)
      questionScores(stat).zipWithIndex.foreach { case (v, i) => attrs.add(s"score${i + 1}", v) }
      attrs.add("total", round2(stat.score))
      indexed(stat.id, "course-eval-stats", attrs)
    }
    val rs = listJsonPaged(rows, datas)
    val meta = rs.getObject("meta", new JsonObject())
    meta.add("scoreColumns", scoreColumns)
    val summary = new JsonObject()
    putNumberArray(summary, "school", averageQuestionScores(datas, scoreColumns))
    meta.add("summary", summary)
    rs.add("meta", meta)
    rs
  }

  /** 学院统计报表（旧 DepartmentStatReport 语义：院系均分与选项分布）。 */
  @response
  @mapping(value = "department-stat-report", methods = "get")
  def departmentStatReport(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    val datas = entityDao.search(query)
    val optionGroups = datas.flatMap(_.questionStats).flatMap(_.optionStats.map(_.option))
      .groupBy(o => (Option(o.name).getOrElse(""), o.proportion))
      .toSeq.sortBy { case ((name, _), _) => name }
    val optionColumns = optionGroups.zipWithIndex.map { case (((name, _), opts), idx) =>
      (s"option_$idx", name, opts.map(_.id).toSet)
    }
    val rows = datas.groupBy(stat => Option(stat.teachDepart).map(_.id).getOrElse(0))
      .toSeq.sortBy(_._1).flatMap { case (departId, stats) =>
        val departName = stats.headOption.flatMap(s => Option(s.teachDepart)).map(_.name).getOrElse("")
        val avg = if (stats.isEmpty) 0d else round2(stats.map(_.score.toDouble).sum / stats.size)
        val counts = mutable.Map.empty[Long, Long].withDefaultValue(0L)
        stats.foreach { stat =>
          stat.questionStats.foreach(_.optionStats.foreach(os => counts.put(os.option.id, counts(os.option.id) + os.amount)))
        }
        val total = optionColumns.map { case (_, _, ids) => ids.map(counts).sum }.sum
        def line(name: String, stdCount: Any, values: Seq[Any]): JsonObject = {
          val attrs = new JsonObject()
          attrs.add("departmentName", name)
          attrs.add("stdCount", stdCount)
          optionColumns.map(_._1).zip(values).foreach { case (key, value) => attrs.add(key, value) }
          indexed(s"dep-$departId-${String.valueOf(stdCount).hashCode}", "department-stats", attrs)
        }
        Seq(
          line(s"$departName（$avg）", "", optionColumns.map(_ => "")),
          line("", total, optionColumns.map { case (_, _, ids) =>
            val count = ids.map(counts).sum
            if (total == 0) 0d else round2(count * 100.0 / total)
          }),
        )
      }
    val rs = listJson(rows)
    val meta = rs.getObject("meta", new JsonObject())
    val optionMeta = new JsonArray()
    optionColumns.foreach { case (key, name, _) =>
      val item = new JsonObject()
      item.add("key", key)
      item.add("name", name)
      optionMeta.add(item)
    }
    meta.add("options", optionMeta)
    rs.add("meta", meta)
    rs
  }

  /** 院系课程统计（旧 DepertmentCourseStat 语义：院系档次分布）。 */
  @response
  @mapping(value = "depertment-course-stat", methods = "get")
  def depertmentCourseStat(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    val datas = entityDao.search(query)

    def countsOf(stats: Iterable[CourseEvalStat]): Map[String, Int] = {
      val counts = mutable.Map.empty[String, Int].withDefaultValue(0)
      stats.foreach { stat => bucketKeyOf(stat.score).foreach(key => counts.put(key, counts(key) + 1)) }
      counts.toMap
    }

    def lines(name: String, stats: Iterable[CourseEvalStat]): Seq[JsonObject] = {
      val counts = countsOf(stats)
      val total = stats.size
      def line(rowName: String, rowType: String, ratio: Boolean): JsonObject = {
        val attrs = new JsonObject()
        attrs.add("departmentName", rowName)
        attrs.add("rowType", rowType)
        bucketKeys.foreach { key =>
          val count = counts.getOrElse(key, 0)
          attrs.add(key, if (ratio) (if (total == 0) 0d else round2(count * 100.0 / total)) else count)
        }
        indexed(s"dep-${name.hashCode}-${rowType.hashCode}", "department-stats", attrs)
      }
      Seq(line(name, "人数", ratio = false), line("", "学院比例（%）", ratio = true))
    }

    val departRows = datas.groupBy(s => Option(s.teachDepart).map(_.id).getOrElse(0))
      .toSeq.sortBy(_._1)
      .flatMap { case (_, stats) =>
        val departName = stats.headOption.flatMap(s => Option(s.teachDepart)).map(_.name).getOrElse("")
        val avg = if (stats.isEmpty) 0d else round2(stats.map(_.score.toDouble).sum / stats.size)
        lines(s"$departName（$avg）", stats)
      }
    val schoolAvg = if (datas.isEmpty) 0d else round2(datas.map(_.score.toDouble).sum / datas.size)
    val rows = departRows ++ lines(s"学校（$schoolAvg）", datas)
    putGradeMeta(listJson(rows))
  }

  /** 明细列表（旧 DetailEvaluateList 语义）。 */
  @response
  @mapping(value = "detail-evaluate-list", methods = "get")
  def detailEvaluateList(): Json = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyList()
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    get("department.id").flatMap(v => Try(v.toInt).toOption) foreach { id =>
      query.where("stat.teachDepart.id = :departId", id)
    }
    query.orderBy("stat.score desc")
    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("seqNo", stat.crn.getOrElse(""))
      attrs.add("teacherName", if (null == stat.teacher) "" else stat.teacher.name)
      attrs.add("release", enrolledCount(stat))
      attrs.add("valid", stat.tickets)
      attrs.add("departName", if (null == stat.teachDepart) "" else stat.teachDepart.name)
      stat.indicatorStats.take(5).zipWithIndex.foreach { case (is, i) =>
        attrs.add(s"indicator${('A' + i).toChar}", is.score)
      }
      attrs.add("total", stat.score)
      indexed(stat.id, "course-eval-stats", attrs)
    }
    listJsonPaged(rows, datas)
  }

  /** 课程详细列表导出（旧 detailEvaluateList 的“导出详细”）。 */
  @mapping(value = "detail-evaluate-list/export", methods = "post")
  def detailEvaluateListExport(): View = {
    val semesterId = requiredSemesterId match {
      case Some(id) => id
      case None => return emptyExcel("课程详细列表.xlsx")
    }
    val query = OqlBuilder.from(classOf[CourseEvalStat], "stat")
    query.where("stat.semester.id = :semesterId", semesterId)
    intParam("department.id") foreach { id =>
      query.where("stat.teachDepart.id = :departId", id)
    }
    query.orderBy("stat.score desc")
    val datas = entityDao.search(query)
    val titles = Seq[Any]("选课号", "教师", "下发", "有效", "院系",
      "A.完全同意", "B.同意", "C.一般", "D.不同意", "E.完全不同意", "总分")
    val rows = datas.map { stat =>
      Seq[Any](
        stat.crn.getOrElse(""),
        if (null == stat.teacher) "" else stat.teacher.name,
        enrolledCount(stat),
        stat.tickets,
        if (null == stat.teachDepart) "" else stat.teachDepart.name) ++
        (0 until 5).map(i => stat.indicatorStats.lift(i).map(_.score).getOrElse("")) :+
        stat.score
    }
    excelView("课程详细列表.xlsx", "课程详细列表", titles, rows)
  }

  /** 课程明细结果（旧 DetailEvaluateResult：题目选项人数）。 */
  @response
  @mapping(value = "detail-evaluate-result", methods = "get")
  def detailEvaluateResult(): Json = {
    val rs = new JsonObject()
    val data = new org.beangle.commons.json.JsonArray()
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
          if (null != questionStat.question && questionStat.question.addition) {
            // 附加题不计入课程明细，与旧 FTL 一致
          } else {
          val row = new JsonObject()
          row.add("id", questionStat.id.toString)
          row.add("type", "course-question-stats")
          row.add("contents", if (null == questionStat.question) "" else questionStat.question.contents)
          Array("optionA", "optionB", "optionC", "optionD", "optionE").zipWithIndex.foreach { case (key, idx) =>
            val amount = options.lift(idx) flatMap { o =>
              questionStat.optionStats.find(_.option.id == o.id).map(_.amount)
            }
            row.add(key, amount.getOrElse(""))
          }
          row.add("average", questionStat.score)
          row.add("stddev", "")
          data.add(row)
          }
        }
      }
    }
    rs.add("data", data)
    rs
  }

  /** 课程明细结果导出（旧 detailEvaluateResult 的“导出详细”）。 */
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

  /** 教师历史评教（旧 evaluateTeachHistory：按 courseEvalStat.id 定位教师）。 */
  @response
  @mapping(value = "evaluate-teach-history", methods = "get")
  def evaluateTeachHistory(): Json = {
    val teacherId = getLong("courseEvalStat.id").orElse(getLong("id"))
    if (teacherId.isEmpty) return emptyList()
    val seed = entityDao.get(classOf[CourseEvalStat], teacherId.get)
    if (null == seed || null == seed.teacher) return emptyList()
    val query = OqlBuilder.from(classOf[CourseEvalStat], "questionnaires")
    query.where("questionnaires.teacher.id = :teaIds", seed.teacher.id)
    query.orderBy("questionnaires.semester.beginOn")
    query.limit(getPageLimit)
    val datas = entityDao.search(query)
    val rows = datas map { stat =>
      val attrs = new JsonObject()
      attrs.add("semester", if (null == stat.semester) ""
      else (if (null == stat.semester.year) stat.semester.code else stat.semester.year.name) + " " + stat.semester.name)
      attrs.add("crn", stat.crn.getOrElse(""))
      attrs.add("courseName", if (null == stat.course) "" else stat.course.name)
      attrs.add("courseTypeName", if (null == stat.category) "" else stat.category.name)
      attrs.add("score", round2(stat.score))
      attrs.add("validTickets", stat.tickets)
      attrs.add("departRank", stat.departRank)
      attrs.add("schoolRank", stat.schoolRank)
      indexed(stat.id, "course-eval-stats", attrs)
    }
    val rs = listJsonPaged(rows, datas)
    val teacher = new JsonObject()
    teacher.add("id", seed.teacher.id.toString)
    teacher.add("name", seed.teacher.name)
    teacher.add("title", seed.teacher.title.map(_.name).getOrElse(""))
    teacher.add("departmentName", if (null == seed.teacher.department) "" else seed.teacher.department.name)
    val meta = rs.getObject("meta", new JsonObject())
    meta.add("teacher", teacher)
    rs.add("meta", meta)
    rs
  }

  // ------------------------------------------------------------------

  /** 旧 stat() 的完整统计流程（按当前模型字段适配：semester 直挂、statType=1）。 */
  private def statInternal(semesterId: Int, project: Project): Unit = {
    // 删除历史统计数据（旧 removeStats 使用已不存在的 les.clazz.semester，改为 les.semester）
    val removeQuery = OqlBuilder.from(classOf[CourseEvalStat], "les")
    removeQuery.where("les.semester.id = :semesterId", semesterId)
    removeQuery.where("les.project = :project", project)
    entityDao.remove(entityDao.search(removeQuery))

    val wtQuery = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    wtQuery.where("questionR.result.clazz.project = :project", project)
    wtQuery.where("questionR.result.clazz.semester.id = :semesterId", semesterId)
    wtQuery.where("questionR.result.statType = 1")
    wtQuery.select("questionR.result.teacher.id, questionR.result.clazz.id, questionR.question.id," +
      " sum(questionR.score), avg(questionR.score)")
    wtQuery.groupBy("questionR.result.teacher.id, questionR.result.clazz.id, questionR.question.id")
    val wtStatMap = mutable.Map.empty[(Long, Long), mutable.Buffer[(Long, Number, Number)]]
    entityDao.search(wtQuery) foreach { a =>
      val key = (toLong(a(0)), toLong(a(1)))
      wtStatMap.getOrElseUpdate(key, mutable.ListBuffer.empty) += ((toLong(a(2)), a(3).asInstanceOf[Number], a(4).asInstanceOf[Number]))
    }

    val wjQuery = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    wjQuery.where("questionR.result.clazz.semester.id = :semesterId", semesterId)
    wjQuery.where("questionR.result.clazz.project = :project", project)
    wjQuery.where("questionR.result.statType = 1")
    wjQuery.select("questionR.result.clazz.id, questionR.result.teacher.id, questionR.result.questionnaire.id," +
      " sum(questionR.score), sum(questionR.score)/count(distinct questionR.result.id), count(distinct questionR.result.id)")
    wjQuery.groupBy("questionR.result.clazz.id, questionR.result.teacher.id, questionR.result.questionnaire.id")
    val wjStat = entityDao.search(wjQuery)

    val tyQuery = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    tyQuery.where("questionR.result.clazz.semester.id = :semesterId", semesterId)
    tyQuery.where("questionR.result.clazz.project = :project", project)
    tyQuery.where("questionR.result.statType = 1")
    tyQuery.where("questionR.result.teacher is not null")
    tyQuery.select("questionR.result.clazz.id, questionR.result.teacher.id, questionR.question.indicator.id," +
      " sum(questionR.score), sum(questionR.score)/count(distinct questionR.result.id)")
    tyQuery.groupBy("questionR.result.clazz.id, questionR.result.teacher.id, questionR.question.indicator.id")
    val typeStatMap = mutable.Map.empty[(Long, Long), mutable.Buffer[(Long, Number, Number)]]
    entityDao.search(tyQuery) foreach { a =>
      val key = (toLong(a(0)), toLong(a(1)))
      typeStatMap.getOrElseUpdate(key, mutable.ListBuffer.empty) += ((toLong(a(2)), a(3).asInstanceOf[Number], a(4).asInstanceOf[Number]))
    }

    val opQuery = OqlBuilder.from[Array[Any]](classOf[QuestionResult].getName, "questionR")
    opQuery.where("questionR.result.clazz.semester.id = :semesterId", semesterId)
    opQuery.where("questionR.result.clazz.project = :project", project)
    opQuery.where("questionR.result.statType = 1")
    opQuery.select("questionR.result.clazz.id, questionR.result.teacher.id, questionR.question.id," +
      " questionR.option.id, count(questionR.id)")
    opQuery.groupBy("questionR.result.clazz.id, questionR.result.teacher.id, questionR.question.id, questionR.option.id")
    val optionStatMap = mutable.Map.empty[(Long, Long, Long), mutable.Buffer[(Long, Number)]]
    entityDao.search(opQuery) foreach { a =>
      val key = (toLong(a(0)), toLong(a(1)), toLong(a(2)))
      optionStatMap.getOrElseUpdate(key, mutable.ListBuffer.empty) += ((toLong(a(3)), a(4).asInstanceOf[Number]))
    }

    val questionMap = entityDao.getAll(classOf[Question]).map(q => (q.id, q)).toMap
    val indicatorMap = entityDao.getAll(classOf[Indicator]).map(i => (i.id, i)).toMap
    val optionMap = entityDao.getAll(classOf[org.openurp.qos.evaluation.base.model.Option]).map(o => (o.id, o)).toMap
    val grades = assessGrades

    wjStat foreach { evaObject =>
      val clazz = entityDao.get(classOf[Clazz], toLong(evaObject(0)))
      val teacher = entityDao.get(classOf[org.openurp.base.hr.model.Teacher], toLong(evaObject(1)))
      if (null != clazz && null != teacher) {
      val stat = new CourseEvalStat
      stat.crn = Some(clazz.crn)
      stat.course = clazz.course
      stat.semester = clazz.semester
      stat.project = clazz.project
      stat.teachDepart = clazz.teachDepart
      stat.teacher = teacher
      stat.teacherDepart = Option(teacher.department).getOrElse(clazz.teachDepart)
      stat.category = clazz.course.categories.toSeq.sortBy(_.id).headOption
        .orElse(Option(entityDao.get(classOf[CourseCategory], 0))).orNull
      stat.updatedAt = Instant.now
      val avgScore = toDouble(evaObject(4))
      stat.score = (math.round(avgScore * 100) / 100.0).toFloat
      stat.grade = gradeOf(stat.score, grades).orNull
      stat.tickets = toLong(evaObject(5)).toInt

      val questionStats = mutable.ListBuffer.empty[CourseQuestionStat]
      wtStatMap.get((stat.teacher.id, clazz.id)) foreach { buffer =>
        buffer foreach { wt =>
          questionMap.get(wt._1) foreach { question =>
            val detailStat = new CourseQuestionStat
            detailStat.question = question
            detailStat.score = wt._3.doubleValue()
            detailStat.stat = stat
            val optionStats = mutable.ListBuffer.empty[CourseOptionStat]
            optionStatMap.get((clazz.id, stat.teacher.id, question.id)) foreach { os =>
              os foreach { o =>
                optionMap.get(o._1) foreach { optionEntity =>
                  val optionStat = new CourseOptionStat
                  optionStat.amount = o._2.intValue()
                  optionStat.option = optionEntity
                  optionStat.questionStat = detailStat
                  optionStats += optionStat
                }
              }
            }
            detailStat.optionStats = optionStats
            questionStats += detailStat
          }
        }
      }
      stat.questionStats = questionStats

      val indicatorStats = mutable.ListBuffer.empty[CourseIndicatorStat]
      typeStatMap.get((clazz.id, stat.teacher.id)) foreach { buffer =>
        buffer foreach { os =>
          indicatorMap.get(os._1) foreach { indicator =>
            val questionTs = new CourseIndicatorStat
            questionTs.score = os._3.doubleValue()
            questionTs.grade = gradeOf(questionTs.score.toFloat, grades).orNull
            questionTs.stat = stat
            questionTs.indicator = indicator
            indicatorStats += questionTs
          }
        }
      }
      stat.indicatorStats = indicatorStats
      entityDao.saveOrUpdate(stat)
      }
    }

    // 排名（旧 Ranker.over 的等价实现：总分降序、院系内分组）
    val rankQuery = OqlBuilder.from(classOf[CourseEvalStat], "les")
    rankQuery.where("les.semester.id = :semesterId", semesterId)
    rankQuery.where("les.project = :project", project)
    val evals = entityDao.search(rankQuery)
    evals.sortWith((x, y) => x.score > y.score).zipWithIndex.foreach { case (x, idx) =>
      x.categoryRank = idx + 1
    }
    evals.groupBy(_.teachDepart).values foreach { departEvals =>
      departEvals.sortWith((x, y) => x.score > y.score).zipWithIndex.foreach { case (x, idx) =>
        x.departRank = idx + 1
      }
    }
    evals.sortWith((x, y) => x.score > y.score).zipWithIndex.foreach { case (x, idx) =>
      x.schoolRank = idx + 1
    }
    entityDao.saveOrUpdate(evals)
  }

  /** AssessGrade 档次区间（好→差，按 minScore 降序）。 */
  private def assessGrades: Seq[AssessGrade] = {
    entityDao.search(OqlBuilder.from(classOf[AssessGrade], "criteriaItem")
      .where("criteriaItem.criteria.id = :id", 1L)).toSeq.sortBy(g => -g.minScore)
  }

  private def gradeRanges: Seq[(Float, Float)] = {
    assessGrades.map(g => (g.minScore, g.maxScore))
  }

  private def gradeOf(score: Float, grades: Seq[AssessGrade]): Option[AssessGrade] = {
    grades.find(g => score >= g.minScore && score <= g.maxScore).orElse(grades.headOption)
  }

  private def bucketKeyOf(score: Float): Option[String] = {
    gradeRanges.zipWithIndex.collectFirst {
      case ((minScore, maxScore), idx)
        if score >= minScore && (score < maxScore || (idx == gradeRanges.size - 1 && score <= maxScore)) => bucketKeys(idx)
    }
  }

  /** 通用档次计数：groupPath 分组 × AssessGrade 区间。 */
  private def bucketCounts(groupPath: String, alias: String,
                           conditions: Map[String, Any],
                           gradeBuckets: Seq[(Float, Float)]): Map[String, Map[String, Int]] = {
    val result = mutable.Map.empty[String, Map[String, Int]]
    gradeBuckets.zipWithIndex foreach { case ((minScore, maxScore), idx) =>
      val query = OqlBuilder.from[Array[Any]](classOf[CourseEvalStat].getName, alias)
      query.select(s"$groupPath, count($alias.id)")
      conditions.zipWithIndex.foreach { case ((path, value), i) =>
        query.where(s"$path = :p$i", value)
      }
      query.where(s"$alias.score >= $minScore and $alias.score < $maxScore")
      query.groupBy(groupPath)
      entityDao.search(query) foreach { a =>
        val key = String.valueOf(a(0))
        result.put(key, result.getOrElse(key, Map.empty) + (bucketKeys(idx) -> toInt(a(1))))
      }
    }
    result.toMap
  }

  /** 评价档次元数据：列 key 与 AssessGrade 顺序一一对应，供 SPA 动态生成表头。 */
  private def gradeMeta(): JsonArray = {
    val arr = new JsonArray()
    assessGrades.zipWithIndex.foreach { case (grade, idx) =>
      val item = new JsonObject()
      item.add("key", bucketKeys.lift(idx).getOrElse(s"grade$idx"))
      item.add("name", grade.name)
      item.add("minScore", grade.minScore)
      item.add("maxScore", grade.maxScore)
      arr.add(item)
    }
    arr
  }

  private def putGradeMeta(rs: JsonObject): JsonObject = {
    val meta = rs.getObject("meta", new JsonObject())
    meta.add("grades", gradeMeta())
    rs.add("meta", meta)
    rs
  }

  /** 按题目顺序取平均分；旧 FTL 用 question.priority 排序。 */
  private def questionScores(stat: CourseEvalStat): Seq[Double] = {
    stat.questionStats.sortBy { qs =>
      if (null == qs.question) (0, 0L) else (qs.question.priority, qs.question.id)
    }.map(qs => round2(qs.score)).toSeq
  }

  private def averageQuestionScores(stats: Iterable[CourseEvalStat], columns: Int): Seq[Double] = {
    if (columns <= 0) return Seq.empty
    val sums = Array.fill(columns)(0d)
    var rows = 0
    stats.foreach { stat =>
      questionScores(stat).zipWithIndex.foreach { case (score, idx) =>
        if (idx < columns) sums(idx) += score
      }
      rows += 1
    }
    sums.toSeq.map(v => if (rows == 0) 0d else round2(v / rows))
  }

  private def round2(value: Double): Double = math.round(value * 100) / 100.0

  private def putNumberArray(target: JsonObject, key: String, values: Seq[Double]): Unit = {
    val arr = new JsonArray()
    values.foreach(v => arr.add(round2(v)))
    target.add(key, arr)
  }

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

  private def departmentMap: Map[Int, Department] = {
    entityDao.getAll(classOf[Department]).map(d => (d.id, d)).toMap
  }

  private def rowResource(id: Long, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", id.toString)
    resource.add("type", "course-eval-stats")
    resource.add("attributes", attrs)
    resource
  }

  private def indexed(id: Any, typ: String, attrs: JsonObject): JsonObject = {
    val resource = new JsonObject()
    resource.add("id", String.valueOf(id))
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

  private def toInt(v: Any): Int = toLong(v).toInt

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

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[CourseEvalStat]("id")
  }
}
