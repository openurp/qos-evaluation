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

package org.xurp.qos.evaluation.app.course.helper

import org.openurp.base.model.Semester
import org.openurp.base.std.model.Student
import org.openurp.edu.clazz.model.Clazz
import scala.compiletime.uninitialized

class EvaluateSearchAdminclass {
  var semester: Semester = uninitialized

  var clazz: Clazz = uninitialized

  var student: Student = uninitialized
  /*
   * 学生需要评教的总人次
   */
  var countAll: Integer = uninitialized

  /*
   * 学生已经评教的人次
   */
  var haveFinish: Integer = uninitialized
  /*
   * 完成率
   */
  var finishRate: Float = uninitialized
}
