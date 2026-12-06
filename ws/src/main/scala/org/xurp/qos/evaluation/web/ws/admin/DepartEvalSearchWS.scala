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

import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.json.JsonAPI.Context
import org.beangle.data.dao.OqlBuilder
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.edu.clazz.model.CourseTaker
import org.openurp.qos.evaluation.clazz.model.{DepartEvalStat, EvaluateResult, QuestionResult, QuestionnaireClazz}
import org.xurp.qos.evaluation.web.ws.JsonApiWS

import scala.util.Try

/** 院系统计明细（旧 departEvalSearch/info）。 */
class DepartEvalSearchWS extends JsonApiWS[DepartEvalStat] {

  /** 院系统计明细（DepartEvalStatIndex 点击查看 -> ?id=DepartEvalStat.id）。 */
  @response
  @mapping(value = "info", methods = "get")
  def infoData(): Json = {
    val rs = new JsonObject()
    val data = new JsonArray()
    getLong("id") foreach { id =>
      val stat = entityDao.get(classOf[DepartEvalStat], id)
      if (null != stat && null != stat.department && null != stat.semester) {
        val depId = stat.department.id
        val semId = stat.semester.id

        val takerQuery = OqlBuilder.from[Array[Any]](
          s"${classOf[CourseTaker].getName} taker, ${classOf[QuestionnaireClazz].getName} qc")
        takerQuery.select("count(distinct taker.id)")
        takerQuery.where("qc.clazz.id = taker.clazz.id")
        takerQuery.where("taker.clazz.department.id = :depId", depId)
        takerQuery.where("taker.clazz.semester.id = :semId", semId)
        val distributed = entityDao.search(takerQuery).headOption
          .flatMap(a => Option(a.head))
          .collect { case n: Number => n.intValue() }.getOrElse(0)

        val resultQuery = OqlBuilder.from[Array[Any]](classOf[EvaluateResult].getName, "er")
        resultQuery.select("count(er.id), sum(case when er.statType = 1 then 1 else 0 end)")
        resultQuery.where("er.department.id = :depId", depId)
        resultQuery.where("er.clazz.semester.id = :semId", semId)
        val resultRow = entityDao.search(resultQuery).headOption.getOrElse(Array[Any](null, null))
        val recovered = resultRow(0) match {
          case n: Number => n.intValue()
          case _ => 0
        }
        val valid = resultRow(1) match {
          case n: Number => n.intValue()
          case _ => 0
        }

        val detail = new JsonObject()
        val dep = new JsonObject()
        dep.add("id", depId.toString)
        dep.add("name", stat.department.name)
        detail.add("department", dep)
        detail.add("semester", stat.semester.name)
        detail.add("totalScore", stat.avgScore)
        detail.add("numbers", distributed)
        detail.add("number2", recovered)
        detail.add("number1", valid)

        // 问题×选项计数，另取问题平均分。
        val optionQuery = OqlBuilder.from[Array[Any]](
          s"${classOf[QuestionResult].getName} qr, ${classOf[EvaluateResult].getName} er")
        optionQuery.select("qr.question.id, qr.question.contents, qr.question.priority," +
          " qr.option.name, qr.option.proportion, count(qr.id)")
        optionQuery.where("qr.result.id = er.id")
        optionQuery.where("er.department.id = :depId", depId)
        optionQuery.where("er.clazz.semester.id = :semId", semId)
        optionQuery.where("er.statType = 1")
        optionQuery.where("qr.question.addition = false")
        optionQuery.groupBy("qr.question.id, qr.question.contents, qr.question.priority," +
          " qr.option.name, qr.option.proportion")
        val optionRows = entityDao.search(optionQuery)

        val scoreQuery = OqlBuilder.from[Array[Any]](
          s"${classOf[QuestionResult].getName} qr, ${classOf[EvaluateResult].getName} er")
        scoreQuery.select("qr.question.id, avg(qr.score)")
        scoreQuery.where("qr.result.id = er.id")
        scoreQuery.where("er.department.id = :depId", depId)
        scoreQuery.where("er.clazz.semester.id = :semId", semId)
        scoreQuery.where("er.statType = 1")
        scoreQuery.where("qr.question.addition = false")
        scoreQuery.groupBy("qr.question.id")
        val scores = entityDao.search(scoreQuery).map { row =>
          val qid = row(0).asInstanceOf[Number].longValue()
          val score = row(1) match {
            case null => 0d
            case n: Number => n.doubleValue()
            case other => Try(other.toString.toDouble).getOrElse(0d)
          }
          (qid, score)
        }.toMap

        val questionIds = optionRows.map(_(0).asInstanceOf[Number].longValue()).distinct
        questionIds.foreach { qid =>
          val groups = optionRows.filter(_(0).asInstanceOf[Number].longValue() == qid)
          val first = groups.head
          val attrs = new JsonObject()
          attrs.add("contents", String.valueOf(first(1)))
          attrs.add("priority", first(2).asInstanceOf[Number].intValue())
          attrs.add("score", scores.getOrElse(qid, 0d))
          val options = new JsonArray()
          groups.sortBy(r => -r(4).asInstanceOf[Number].doubleValue()).foreach { r =>
            val o = new JsonObject()
            o.add("name", String.valueOf(r(3)))
            o.add("proportion", r(4).asInstanceOf[Number].doubleValue())
            o.add("count", r(5).asInstanceOf[Number].intValue())
            options.add(o)
          }
          attrs.add("options", options)
          val resource = new JsonObject()
          resource.add("id", qid.toString)
          resource.add("type", "depart-eval-search-questions")
          resource.add("attributes", attrs)
          data.add(resource)
        }

        val meta = new JsonObject()
        meta.add("detail", detail)
        rs.add("meta", meta)
      }
    }
    rs.add("data", data)
    rs
  }

  override protected def configJsonApi(ctx: Context): Unit = {
    ctx.include[DepartEvalStat]("id")
  }
}
