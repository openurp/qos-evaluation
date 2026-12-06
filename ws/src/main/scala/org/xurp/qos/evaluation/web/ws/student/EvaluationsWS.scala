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

package org.xurp.qos.evaluation.web.ws.student

import org.beangle.commons.collection.Collections
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.OqlBuilder
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.hr.model.Teacher
import org.openurp.base.std.model.Student
import org.openurp.edu.clazz.model.Clazz
import org.openurp.qos.evaluation.base.model.{Option, Question}
import org.openurp.qos.evaluation.clazz.model.{EvaluateResult, QuestionResult, QuestionnaireClazz}
import org.openurp.starter.web.support.StudentWSSupport
import org.xurp.qos.evaluation.app.course.service.StdEvaluateSwitchService

import java.time.Instant
import scala.compiletime.uninitialized
import scala.util.Try

/** 学生问卷评教 WS：问卷装载 + 提交（移植旧 student CourseAction.loadQuestionnaire/save）。 */
class EvaluationsWS extends StudentWSSupport {

  var evaluateSwitchService: StdEvaluateSwitchService = uninitialized

  /** 问卷装载（CourseLoadQuestionnaire.vue GET，data[0] 顶层为扁平结构）。 */
  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    getLong("clazz.id") match {
      case None => emptyDoc
      case Some(clazzId) =>
        val clazz = entityDao.get(classOf[Clazz], clazzId)
        if (null == clazz) {
          error(400, "找不到该课程!")
        } else {
          val questionnaireClazzs = entityDao.findBy(classOf[QuestionnaireClazz], "clazz.id", List(clazz.id))
          if (questionnaireClazzs.isEmpty) {
            error(400, "缺失评教问卷!")
          } else {
            val evaluateSwitchs = evaluateSwitchService.getEvaluateSwitch(clazz.semester, clazz.project)
            if (evaluateSwitchs.isEmpty) {
              error(400, "现在还没有开放课程评教!")
            } else {
              val evaluateSwitch = evaluateSwitchs.head
              if (!evaluateSwitch.isOpenedAt(Instant.now)) {
                error(400, "不在课程评教开放时间内,开放时间为：" + evaluateSwitch.beginAt + "～" + evaluateSwitch.endAt)
              } else {
                questionnaireDoc(clazz, questionnaireClazzs.head)
              }
            }
          }
        }
    }
  }

  /** 提交评教结果（CourseLoadQuestionnaire.vue postForm，参数同旧 save）。 */
  @response
  @mapping(value = "", methods = "post")
  def save(): JsonObject = {
    try {
      val clazzId = getLong("clazz.id") match {
        case Some(id) => id
        case None => return message("缺少课程参数")
      }
      val teacherIds = Strings.splitToLong(get("teacher.ids", ""))
      val teacherId = getLong("teacherId").orElse(teacherIds.headOption).getOrElse(0L)
      val std = currentStudent
      if (null == std) return message("找不到学生信息")
      val query = OqlBuilder.from(classOf[QuestionnaireClazz], "questionnaireClazz")
      query.where("questionnaireClazz.clazz.id = :clazzId", clazzId)
      val questionnaireClazzs = entityDao.search(query)
      if (questionnaireClazzs.isEmpty) return message("缺失评教问卷!")
      val questionnaireClazz = questionnaireClazzs.head

      var evaluateResults: Seq[EvaluateResult] = Seq.empty
      val queryResult = OqlBuilder.from(classOf[EvaluateResult], "evaluateResult")
      queryResult.where("evaluateResult.clazz.id = :clazzId", clazzId)
      queryResult.where("evaluateResult.student = :std", std)
      if (teacherIds.isEmpty) {
        evaluateResults = entityDao.search(queryResult)
      } else if (teacherIds.size == 1) {
        queryResult.where("evaluateResult.teacher.id = :teacherId", teacherId)
        evaluateResults = entityDao.search(queryResult)
      } else {
        queryResult.where("evaluateResult.teacher.id in (:teacherIds)", teacherIds)
        evaluateResults = entityDao.search(queryResult)
      }

      var clazz: Clazz = null
      val newTeacherIds = Collections.newBuffer[Long]
      if (evaluateResults.nonEmpty) {
        evaluateResults foreach { evaluateResult =>
          clazz = evaluateResult.clazz
          val teacher = evaluateResult.teacher
          if (null != teacher) newTeacherIds += teacher.id
          val questionResults = evaluateResult.questionResults
          val questions = questionnaireClazz.questionnaire.questions
          val oldQuestions = Collections.newBuffer[Question]
          questionResults foreach { questionResult => oldQuestions += questionResult.question }
          questions foreach { question =>
            if (!oldQuestions.contains(question)) {
              val optionId = getLong("select" + question.id).getOrElse(0L)
              val option = entityDao.get(classOf[Option], optionId)
              val questionResult = new QuestionResult()
              questionResult.indicator = question.indicator
              questionResult.question = question
              questionResult.option = option
              questionResult.result = evaluateResult
              evaluateResult.questionResults += questionResult
            }
          }
          questionResults foreach { questionResult =>
            val question = questionResult.question
            val optionId = getLong("select" + question.id).getOrElse(0L)
            if (optionId == 0L) {
              questionResult.result = null
              entityDao.remove(questionResult)
            } else if (null == questionResult.option || !questionResult.option.id.equals(optionId)) {
              val option = entityDao.get(classOf[Option], optionId)
              questionResult.option = option
              questionResult.score = question.score * option.proportion.floatValue()
            }
          }
          entityDao.saveOrUpdate(questionResults)
        }
        // 一门课有新增教师，为新增教师补建评教记录
        if (teacherIds.size > newTeacherIds.size) {
          val newId = teacherIds.find(id => !newTeacherIds.contains(id)).getOrElse(0L)
          if (newId != 0L) {
            val evaluateResult = new EvaluateResult()
            evaluateResult.clazz = clazz
            evaluateResult.department = clazz.teachDepart
            evaluateResult.student = std
            evaluateResult.statType = 1
            evaluateResult.teacher = entityDao.get(classOf[Teacher], newId)
            evaluateResult.updatedAt = Instant.now
            questionnaireClazz.questionnaire.questions foreach { question =>
              val optionId = getLong("select" + question.id).getOrElse(0L)
              val option = entityDao.get(classOf[Option], optionId)
              val questionResult = new QuestionResult()
              questionResult.question = question
              questionResult.indicator = question.indicator
              questionResult.result = evaluateResult
              questionResult.option = option
              questionResult.score = question.score * option.proportion.floatValue()
              evaluateResult.questionnaire = questionnaireClazz.questionnaire
              evaluateResult.questionResults += questionResult
            }
            evaluateResult.score = evaluateResult.questionResults.foldLeft(0f)(_ + _.score)
            entityDao.saveOrUpdate(evaluateResult)
          }
        }
      } else {
        clazz = entityDao.get(classOf[Clazz], clazzId)
        val teachers = entityDao.find(classOf[Teacher], teacherIds)
        val questionnaire = questionnaireClazz.questionnaire
        if (questionnaire == null || questionnaire.questions == null) {
          return message("评教问卷有误!")
        }
        if (teachers.size == 1) {
          val evaluateResult = new EvaluateResult()
          evaluateResult.clazz = clazz
          evaluateResult.department = clazz.teachDepart
          evaluateResult.student = std
          evaluateResult.teacher = teachers.head
          evaluateResult.statType = 1
          evaluateResult.updatedAt = Instant.now
          questionnaire.questions foreach { question =>
            val optionId = getLong("select" + question.id).getOrElse(0L)
            val option = entityDao.get(classOf[Option], optionId)
            val questionResult = new QuestionResult()
            questionResult.question = question
            questionResult.indicator = question.indicator
            questionResult.result = evaluateResult
            questionResult.option = option
            questionResult.score = question.score * option.proportion.floatValue()
            evaluateResult.questionnaire = questionnaire
            evaluateResult.questionResults += questionResult
          }
          evaluateResult.score = evaluateResult.questionResults.foldLeft(0f)(_ + _.score)
          entityDao.saveOrUpdate(evaluateResult)
        } else if (teachers.size > 1 && !questionnaireClazz.evaluateByTeacher) {
          teachers foreach { teacher =>
            val evaluateResult = new EvaluateResult()
            evaluateResult.clazz = clazz
            evaluateResult.statType = 1
            evaluateResult.department = clazz.teachDepart
            evaluateResult.student = std
            evaluateResult.teacher = teacher
            evaluateResult.updatedAt = Instant.now
            questionnaire.questions foreach { question =>
              val optionId = getLong("select" + question.id).getOrElse(0L)
              val option = entityDao.get(classOf[Option], optionId)
              val questionResult = new QuestionResult()
              questionResult.question = question
              questionResult.indicator = question.indicator
              questionResult.result = evaluateResult
              questionResult.option = option
              questionResult.score = question.score * option.proportion.floatValue()
              evaluateResult.questionnaire = questionnaire
              evaluateResult.questionResults += questionResult
            }
            evaluateResult.score = evaluateResult.questionResults.foldLeft(0f)(_ + _.score)
            entityDao.saveOrUpdate(evaluateResult)
          }
        }
      }
      message("保存成功")
    } catch {
      case e: Exception =>
        e.printStackTrace()
        message("保存失败")
    }
  }

  /** data[0]：clazz/questionnaire/teachers/questions 顶层扁平（视图直接读 doc.data[0]）。 */
  private def questionnaireDoc(clazz: Clazz, questionnaireClazz: QuestionnaireClazz): Json = {
    val res = new JsonObject()
    res.add("id", clazz.id.toString)
    res.add("type", "evaluations")
    val clazzJson = new JsonObject()
    clazzJson.add("id", clazz.id.toString)
    val course = new JsonObject()
    if (null != clazz.course) {
      course.add("code", clazz.course.code)
      course.add("name", clazz.course.name)
    }
    clazzJson.add("course", course)
    res.add("clazz", clazzJson)

    val questionnaire = questionnaireClazz.questionnaire
    val qn = new JsonObject()
    if (null != questionnaire) {
      qn.add("id", questionnaire.id.toString)
      qn.add("title", questionnaire.title)
    }
    res.add("questionnaire", qn)

    val teachers = clazz.teachers.toList
    res.add("teachers", teachers.map { teacher =>
      val tj = new JsonObject()
      tj.add("id", teacher.id.toString)
      tj.add("name", teacher.name)
      val user = new JsonObject()
      user.add("name", teacher.name)
      tj.add("user", user)
      tj
    })
    res.add("teacherName", teachers.map(_.name).mkString("、"))
    res.add("evaluateByTeacher", questionnaireClazz.evaluateByTeacher)

    val questions = if (null == questionnaire || null == questionnaire.questions) {
      Seq.empty[Question]
    } else {
      questionnaire.questions.sortBy(q => (q.priority, q.id))
    }
    val qArr = new JsonArray()
    questions foreach { question =>
      val qj = new JsonObject()
      qj.add("id", question.id.toString)
      qj.add("contents", question.contents)
      qj.add("priority", question.priority)
      qj.add("score", question.score)
      if (null != question.indicator) {
        val indicator = new JsonObject()
        indicator.add("id", question.indicator.id.toString)
        indicator.add("name", question.indicator.name)
        qj.add("indicator", indicator)
        qj.add("questionType", indicator)
      }
      if (null != question.optionGroup) {
        val group = question.optionGroup
        val og = new JsonObject()
        og.add("id", group.id.toString)
        og.add("name", group.name)
        val opts = new JsonArray()
        group.options.toSeq.sortBy(_.id) foreach { option =>
          val oj = new JsonObject()
          oj.add("id", option.id.toString)
          oj.add("name", option.name)
          opts.add(oj)
        }
        og.add("options", opts)
        qj.add("optionGroup", og)
        qj.add("options", opts)
      }
      qArr.add(qj)
    }
    res.add("questions", qArr)
    val doc = new JsonObject()
    val data = new JsonArray()
    data.add(res)
    doc.add("data", data)
    doc
  }

  private def emptyDoc: Json = {
    val doc = new JsonObject()
    doc.add("data", new JsonArray())
    doc
  }

  protected def message(msg: String): JsonObject = {
    val r = new JsonObject()
    val meta = new JsonObject()
    r.add("meta", meta)
    meta.add("message", msg)
    r
  }

  /** 非学生会话下 StudentWSSupport.getStudent 会抛异常，这里降级为 null。 */
  private def currentStudent: Student = Try(getStudent).toOption.orNull
}
