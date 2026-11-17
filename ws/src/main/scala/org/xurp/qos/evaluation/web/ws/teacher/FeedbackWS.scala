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

package org.xurp.qos.evaluation.web.ws.teacher

import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.OqlBuilder
import org.beangle.she.webmvc.QueryHelper
import org.beangle.webmvc.annotation.{mapping, response}
import org.openurp.base.model.Semester
import org.openurp.qos.evaluation.clazz.model.Feedback
import org.openurp.starter.web.support.TeacherWSSupport

import java.time.{Instant, LocalDateTime, LocalDate, ZoneId}
import java.time.format.DateTimeFormatter

/** 教师过程评教 WS（GET /teacher/feedback.jsonapi，移植旧 teacher FeedbackAction）。 */
class FeedbackWS extends TeacherWSSupport {

  private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  /** 按课程序号分组的文字评教（FeedbackIndex.vue 自行展平 data[].feedbacks）。 */
  @response
  @mapping(value = "", methods = "get")
  def index(): Json = {
    val me = getTeacher
    val doc = new JsonObject()
    val data = new JsonArray()
    if (null != me) {
      val semester = currentSemester
      if (null != semester) {
        val fbQuery = OqlBuilder.from(classOf[Feedback], "fb")
        fbQuery.where("fb.semester = :semester", semester)
        fbQuery.where("fb.teacher = :teacher", me)
        fbQuery.orderBy("fb.crn")
        val feedbacks = entityDao.search(fbQuery)
        feedbacks.groupBy(_.crn).toSeq.sortBy(_._1) foreach { case (crn, list) =>
          val group = new JsonObject()
          group.add("id", crn)
          group.add("type", "feedback-groups")
          group.add("crn", crn)
          val course = new JsonObject()
          val head = list.head
          if (null != head.course) {
            course.add("id", head.course.id.toString)
            course.add("code", head.course.code)
            course.add("name", head.course.name)
          }
          group.add("course", course)
          val arr = new JsonArray()
          list.sortBy(fb => if (null == fb.updatedAt) Instant.EPOCH else fb.updatedAt).reverse foreach { fb =>
            val item = new JsonObject()
            item.add("id", fb.id.toString)
            item.add("grade", fb.grade)
            item.add("contents", fb.contents)
            item.add("updatedAt", formatTime(fb.updatedAt))
            arr.add(item)
          }
          group.add("feedbacks", arr)
          data.add(group)
        }
        doc.add("meta", {
          val meta = new JsonObject()
          val page = new JsonObject()
          page.add("number", QueryHelper.pageIndex)
          page.add("size", QueryHelper.pageSize)
          page.add("total", data.length)
          meta.add("page", page)
          meta.add("stdCount", feedbacks.map(_.std).distinct.size)
          meta
        })
      }
    }
    doc.add("data", data)
    if (!doc.get("meta").isDefined) {
      val meta = new JsonObject()
      val page = new JsonObject()
      page.add("number", QueryHelper.pageIndex)
      page.add("size", QueryHelper.pageSize)
      page.add("total", 0)
      meta.add("page", page)
      doc.add("meta", meta)
    }
    doc
  }

  /** 当前学期：优先 semester.id 参数，否则取包含今天的学期，最后回退最近开学的学期。 */
  private def currentSemester: Semester = {
    getInt("semester.id") match {
      case Some(id) => entityDao.get(classOf[Semester], id)
      case None =>
        val query = OqlBuilder.from(classOf[Semester], "semester")
        query.where(":now between semester.beginOn and semester.endOn", LocalDate.now)
        val semesters = entityDao.search(query)
        if (semesters.nonEmpty) semesters.head
        else {
          val latest = OqlBuilder.from(classOf[Semester], "semester").orderBy("desc(semester.beginOn)")
          val all = entityDao.search(latest)
          if (all.nonEmpty) all.head else null
        }
    }
  }

  private def formatTime(instant: Instant): String = {
    if (null == instant) "" else LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(timeFormatter)
  }
}
